package tn.esprit.autoloc.appointement.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.appointement.client.GarageClient;
import tn.esprit.autoloc.appointement.client.VehicleGateway;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.dto.GarageServiceDto;
import tn.esprit.autoloc.appointement.dto.RescheduleRequest;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;
import tn.esprit.autoloc.appointement.dto.VehicleInfoDto;
import tn.esprit.autoloc.appointement.dto.VerifiedBookingRequest;
import tn.esprit.autoloc.appointement.exception.BusinessException;
import tn.esprit.autoloc.appointement.exception.ResourceNotFoundException;
import tn.esprit.autoloc.appointement.exception.SlotTakenException;
import tn.esprit.autoloc.appointement.messaging.OutboxRecorder;
import tn.esprit.autoloc.appointement.model.*;
import tn.esprit.autoloc.appointement.repository.AppointmentHistoryRepository;
import tn.esprit.autoloc.appointement.repository.AppointmentRepository;
import tn.esprit.autoloc.appointement.repository.OutboxEventRepository;
import tn.esprit.autoloc.appointement.repository.ProcessedEventRepository;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final int MAX_RESCHEDULES = 2;
    private static final long MIN_HOURS_BEFORE_START = 24;

    private final AppointmentRepository appointmentRepository;
    private final AppointmentHistoryRepository historyRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final GarageClient garageClient;
    private final VehicleGateway vehicleGateway;
    private final OutboxRecorder outboxRecorder;

    @Transactional
    public Appointment book(AppointmentRequest request) {
        OffsetDateTime endAt = resolveAndValidateEndAt(request.getStartAt(), request.getEndAt());
        ensureMechanicQualified(request.getGarageId(), request.getMechanicId(), request.getServiceId());

        if (request.getMechanicId() != null
                && appointmentRepository.existsOverlappingSlot(
                request.getMechanicId(), null, request.getStartAt(), endAt)) {
            List<SlotAlternativeDto> alternatives = findAlternatives(
                    request.getGarageId(),
                    request.getServiceId(),
                    request.getMechanicId(),
                    request.getStartAt(),
                    null);
            throw new SlotTakenException(null, alternatives);
        }

        Appointment appointment = Appointment.builder()
                .customerId(request.getCustomerId())
                .vehicleId(request.getVehicleId())
                .garageId(request.getGarageId())
                .garageOwnerId(request.getGarageOwnerId())
                .serviceId(request.getServiceId())
                .serviceName(request.getServiceName())
                .price(request.getPrice())
                .mechanicId(request.getMechanicId())
                .mechanicUserId(request.getMechanicUserId())
                .startAt(request.getStartAt())
                .endAt(endAt)
                .vehicleVerified(request.isVehicleVerified())
                .vehicleSnapshot(request.getVehicleSnapshot())
                .status(AppointmentStatus.PENDING)
                .rescheduleCount(0)
                .build();

        appointment.addHistory(AppointmentStatus.PENDING, request.getCustomerId());
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_BOOKED", saved, null);
        return saved;
    }

    /**
     * Métier synchrone multi-MS #2 (VEHICLE + GARAGE) :
     * - Vérifie l'existence du service dans le catalogue GARAGE et applique prix/durée côté serveur.
     * - Vérifie la qualification du mécanicien et l'absence de chevauchement (sinon 409 + alternatives).
     * - Vérifie le véhicule via VEHICLE (protégé par Circuit Breaker) pour remplir vehicleSnapshot.
     */
    @Transactional
    public Appointment bookVerified(VerifiedBookingRequest request, boolean forceVehicleDown) {
        if (request.getStartAt() == null) {
            throw new BusinessException("INVALID_DATE", "startAt est obligatoire.");
        }

        // 1. Catalogue GARAGE -> tarif et durée fiables (non modifiables par le client)
        GarageServiceDto service = garageClient.getServiceCatalog(request.getGarageId()).stream()
                .filter(s -> request.getServiceId().equals(s.getServiceId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Service " + request.getServiceId() + " introuvable dans le garage " + request.getGarageId()));

        int durationMin = (service.getDurationMin() != null && service.getDurationMin() > 0)
                ? service.getDurationMin()
                : 60;
        OffsetDateTime endAt = request.getStartAt().plusMinutes(durationMin);

        // 2. Qualification mécanicien + chevauchement
        ensureMechanicQualified(request.getGarageId(), request.getMechanicId(), request.getServiceId());
        if (request.getMechanicId() != null
                && appointmentRepository.existsOverlappingSlot(
                request.getMechanicId(), null, request.getStartAt(), endAt)) {
            List<SlotAlternativeDto> alternatives = findAlternatives(
                    request.getGarageId(),
                    request.getServiceId(),
                    request.getMechanicId(),
                    request.getStartAt(),
                    null);
            throw new SlotTakenException(null, alternatives);
        }

        // 3. Vérification VEHICLE protégée par Circuit Breaker (repli gracieux si DOWN)
        Optional<VehicleInfoDto> vehicleOpt = vehicleGateway.getVehicle(request.getVehicleId(), forceVehicleDown);
        boolean vehicleVerified = vehicleOpt.isPresent();
        VehicleSnapshot snapshot = vehicleOpt.map(v -> VehicleSnapshot.builder()
                .brand(v.getBrand())
                .model(v.getModel())
                .vehicleYear(v.getYear() != null ? v.getYear() : 0)
                .build()).orElse(null);

        StringBuilder notice = new StringBuilder();
        if (!vehicleVerified) {
            notice.append("Véhicule non vérifié (service VEHICLE indisponible)");
        }
        PartsStatus partsStatus = PartsStatus.NONE;
        if (request.getOrderId() != null) {
            partsStatus = PartsStatus.WAITING_PARTS;
            if (notice.length() > 0) {
                notice.append(" ; ");
            }
            notice.append("En attente du paiement de la commande #").append(request.getOrderId());
        }

        Appointment appointment = Appointment.builder()
                .customerId(request.getCustomerId())
                .vehicleId(request.getVehicleId())
                .garageId(request.getGarageId())
                .serviceId(service.getServiceId())
                .serviceName(service.getName())
                .price(service.getPrice())
                .mechanicId(request.getMechanicId())
                .startAt(request.getStartAt())
                .endAt(endAt)
                .vehicleVerified(vehicleVerified)
                .vehicleSnapshot(snapshot)
                .orderId(request.getOrderId())
                .partsStatus(partsStatus)
                .notice(notice.length() > 0 ? notice.toString() : null)
                .status(AppointmentStatus.PENDING)
                .rescheduleCount(0)
                .build();

        appointment.addHistory(AppointmentStatus.PENDING, request.getCustomerId());
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_BOOKED", saved, null);
        return saved;
    }

    public List<Appointment> getAll() {
        return appointmentRepository.findAll();
    }

    public List<OutboxEvent> getOutbox() {
        return outboxEventRepository.findAll();
    }

    public List<ProcessedEvent> getProcessedEvents() {
        return processedEventRepository.findAll();
    }

    @Transactional
    public Appointment linkOrder(UUID id, Long orderId, UUID changedBy) {
        if (orderId == null) {
            throw new BusinessException("INVALID_ORDER_ID", "orderId est obligatoire.");
        }
        Appointment appointment = getById(id);
        appointment.setOrderId(orderId);
        appointment.setPartsStatus(PartsStatus.WAITING_PARTS);
        appointment.setNotice("En attente du paiement de la commande #" + orderId);
        appointment.addHistory(appointment.getStatus(), changedBy);
        Appointment saved = appointmentRepository.save(appointment);
        outboxRecorder.record("APPOINTMENT_ORDER_LINKED", saved, null);
        return saved;
    }

    public Appointment getById(UUID id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rendez-vous introuvable : " + id));
    }

    public List<AppointmentHistory> getHistory(UUID appointmentId) {
        getById(appointmentId);
        return historyRepository.findByAppointmentIdOrderByChangedAtAsc(appointmentId);
    }

    @Transactional
    public Appointment update(UUID id, AppointmentRequest request) {
        Appointment existing = getById(id);

        if (existing.getStatus() == AppointmentStatus.COMPLETED
                || existing.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BusinessException("INVALID_STATUS",
                    "Un rendez-vous COMPLETED ou CANCELLED ne peut pas être modifié.");
        }

        OffsetDateTime endAt = resolveAndValidateEndAt(request.getStartAt(), request.getEndAt());
        ensureMechanicQualified(request.getGarageId(), request.getMechanicId(), request.getServiceId());

        if (request.getMechanicId() != null
                && appointmentRepository.existsOverlappingSlot(
                request.getMechanicId(), id, request.getStartAt(), endAt)) {
            List<SlotAlternativeDto> alternatives = findAlternatives(
                    request.getGarageId(),
                    request.getServiceId(),
                    request.getMechanicId(),
                    request.getStartAt(),
                    id);
            throw new SlotTakenException(id, alternatives);
        }

        existing.setVehicleId(request.getVehicleId());
        existing.setGarageId(request.getGarageId());
        existing.setGarageOwnerId(request.getGarageOwnerId());
        existing.setServiceId(request.getServiceId());
        existing.setServiceName(request.getServiceName());
        existing.setPrice(request.getPrice());
        existing.setMechanicId(request.getMechanicId());
        existing.setMechanicUserId(request.getMechanicUserId());
        existing.setStartAt(request.getStartAt());
        existing.setEndAt(endAt);
        existing.setVehicleVerified(request.isVehicleVerified());
        existing.setVehicleSnapshot(request.getVehicleSnapshot());
        existing.addHistory(existing.getStatus(), request.getCustomerId());
        return appointmentRepository.save(existing);
    }

    @Transactional
    public Appointment confirm(UUID id, UUID changedBy) {
        Appointment appointment = getById(id);
        appointment.confirm(changedBy);
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_CONFIRMED", saved, null);
        return saved;
    }

    @Transactional
    public Appointment cancel(UUID id, String reason, UUID changedBy) {
        Appointment appointment = getById(id);
        appointment.cancel(reason, changedBy);
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_CANCELLED", saved, reason);
        return saved;
    }

    @Transactional
    public Appointment complete(UUID id, UUID changedBy) {
        Appointment appointment = getById(id);
        appointment.complete(changedBy);
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_COMPLETED", saved, null);
        return saved;
    }

    @Transactional
    public void delete(UUID id) {
        Appointment appointment = getById(id);
        appointmentRepository.delete(appointment);
    }

    @Transactional
    public Appointment reschedule(UUID id, RescheduleRequest request) {
        Appointment appointment = getById(id);

        if (appointment.getStatus() != AppointmentStatus.PENDING
                && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BusinessException("INVALID_STATUS",
                    "Seul un rendez-vous PENDING ou CONFIRMED peut être reprogrammé.");
        }

        if (appointment.getRescheduleCount() >= MAX_RESCHEDULES) {
            throw new BusinessException("RESCHEDULE_LIMIT",
                    "Limite de 2 reprogrammations atteinte.");
        }

        if (appointment.getStartAt() == null) {
            throw new BusinessException("INVALID_DATE", "Ce rendez-vous n'a pas de date de début.");
        }
        OffsetDateTime now = OffsetDateTime.now();
        long hoursUntilStart = ChronoUnit.HOURS.between(now, appointment.getStartAt());
        if (hoursUntilStart < MIN_HOURS_BEFORE_START) {
            throw new BusinessException("TOO_LATE",
                    "Reprogrammation impossible à moins de 24 h du rendez-vous.");
        }

        OffsetDateTime newStart = request.getStartAt();
        OffsetDateTime newEnd = resolveAndValidateEndAt(newStart, request.getEndAt());
        Long mechanicId = request.getMechanicId() != null
                ? request.getMechanicId()
                : appointment.getMechanicId();

        ensureMechanicQualified(appointment.getGarageId(), mechanicId, appointment.getServiceId());

        if (mechanicId != null
                && appointmentRepository.existsOverlappingSlot(mechanicId, id, newStart, newEnd)) {
            List<SlotAlternativeDto> alternatives = findAlternatives(
                    appointment.getGarageId(),
                    appointment.getServiceId(),
                    appointment.getMechanicId(),
                    appointment.getStartAt(),
                    id);
            throw new SlotTakenException(id, alternatives);
        }

        appointment.reschedule(newStart, newEnd, mechanicId, request.getChangedBy());
        Appointment saved = appointmentRepository.save(appointment);

        recordOutbox("APPOINTMENT_RESCHEDULED", saved, null);
        return saved;
    }

    public List<SlotAlternativeDto> getAlternatives(UUID id) {
        Appointment appointment = getById(id);
        return findAlternatives(
                appointment.getGarageId(),
                appointment.getServiceId(),
                appointment.getMechanicId(),
                appointment.getStartAt(),
                appointment.getId());
    }

    private OffsetDateTime resolveAndValidateEndAt(OffsetDateTime startAt, OffsetDateTime endAt) {
        if (startAt == null) {
            throw new BusinessException("INVALID_DATE", "startAt est obligatoire.");
        }
        OffsetDateTime resolvedEnd = endAt != null ? endAt : startAt.plusHours(1);
        if (!resolvedEnd.isAfter(startAt)) {
            throw new BusinessException("INVALID_DATE_RANGE", "endAt doit être postérieur à startAt.");
        }
        return resolvedEnd;
    }

    private void ensureMechanicQualified(Long garageId, Long mechanicId, Long serviceId) {
        if (mechanicId != null && !garageClient.isMechanicQualified(garageId, mechanicId, serviceId)) {
            throw new BusinessException("MECHANIC_NOT_QUALIFIED",
                    "Le mécanicien n'est pas qualifié pour ce service.");
        }
    }

    private List<SlotAlternativeDto> findAlternatives(Long garageId,
                                                      Long serviceId,
                                                      Long mechanicId,
                                                      OffsetDateTime startAt,
                                                      UUID excludeId) {
        OffsetDateTime from = startAt != null ? startAt : OffsetDateTime.now().plusDays(1);

        List<SlotAlternativeDto> proposed = garageClient.computeSlots(
                garageId,
                serviceId,
                mechanicId,
                from,
                5);

        return proposed.stream()
                .filter(slot -> slot.getMechanicId() == null
                        || !appointmentRepository.existsOverlappingSlot(
                        slot.getMechanicId(),
                        excludeId,
                        slot.getStartAt(),
                        slot.getEndAt()))
                .limit(3)
                .toList();
    }

    private void recordOutbox(String type, Appointment appointment, String reason) {
        outboxRecorder.record(type, appointment, reason);
    }
}
