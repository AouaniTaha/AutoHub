package tn.esprit.autoloc.appointement.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.appointement.client.GarageClient;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.dto.RescheduleRequest;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;
import tn.esprit.autoloc.appointement.exception.BusinessException;
import tn.esprit.autoloc.appointement.exception.SlotTakenException;
import tn.esprit.autoloc.appointement.model.*;
import tn.esprit.autoloc.appointement.repository.AppointmentHistoryRepository;
import tn.esprit.autoloc.appointement.repository.AppointmentRepository;
import tn.esprit.autoloc.appointement.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final int MAX_RESCHEDULES = 2;
    private static final long MIN_HOURS_BEFORE_START = 24;

    private final AppointmentRepository appointmentRepository;
    private final AppointmentHistoryRepository historyRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final GarageClient garageClient;

    @Transactional
    public Appointment book(AppointmentRequest request) {
        OffsetDateTime endAt = request.getEndAt() != null
                ? request.getEndAt()
                : request.getStartAt().plusHours(1);

        if (request.getMechanicId() != null
                && appointmentRepository.existsOverlappingSlot(
                request.getMechanicId(), null, request.getStartAt(), endAt)) {
            throw new BusinessException("SLOT_TAKEN", "Créneau déjà pris pour ce mécanicien.");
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
        recordOutbox("APPOINTMENT_BOOKED", saved.getId(),
                "{\"appointmentId\":\"" + saved.getId() + "\",\"status\":\"PENDING\"}");
        return saved;
    }

    public List<Appointment> getAll() {
        return appointmentRepository.findAll();
    }

    public List<OutboxEvent> getOutbox() {
        return outboxEventRepository.findAll();
    }

    public Appointment getById(UUID id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Rendez-vous introuvable : " + id));
    }

    public List<AppointmentHistory> getHistory(UUID appointmentId) {
        getById(appointmentId);
        return historyRepository.findByAppointmentIdOrderByChangedAtAsc(appointmentId);
    }

    @Transactional
    public Appointment update(UUID id, AppointmentRequest request) {
        Appointment existing = getById(id);
        existing.setVehicleId(request.getVehicleId());
        existing.setGarageId(request.getGarageId());
        existing.setGarageOwnerId(request.getGarageOwnerId());
        existing.setServiceId(request.getServiceId());
        existing.setServiceName(request.getServiceName());
        existing.setPrice(request.getPrice());
        existing.setMechanicId(request.getMechanicId());
        existing.setMechanicUserId(request.getMechanicUserId());
        existing.setStartAt(request.getStartAt());
        existing.setEndAt(request.getEndAt());
        existing.setVehicleVerified(request.isVehicleVerified());
        existing.setVehicleSnapshot(request.getVehicleSnapshot());
        return appointmentRepository.save(existing);
    }

    @Transactional
    public Appointment confirm(UUID id, UUID changedBy) {
        Appointment appointment = getById(id);
        appointment.confirm(changedBy);
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_CONFIRMED", saved.getId(),
                "{\"appointmentId\":\"" + saved.getId() + "\",\"status\":\"CONFIRMED\"}");
        return saved;
    }

    @Transactional
    public Appointment cancel(UUID id, String reason, UUID changedBy) {
        Appointment appointment = getById(id);
        appointment.cancel(reason, changedBy);
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_CANCELLED", saved.getId(),
                "{\"appointmentId\":\"" + saved.getId() + "\",\"status\":\"CANCELLED\"}");
        return saved;
    }

    @Transactional
    public Appointment complete(UUID id, UUID changedBy) {
        Appointment appointment = getById(id);
        appointment.complete(changedBy);
        Appointment saved = appointmentRepository.save(appointment);
        recordOutbox("APPOINTMENT_COMPLETED", saved.getId(),
                "{\"appointmentId\":\"" + saved.getId() + "\",\"status\":\"COMPLETED\"}");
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

        OffsetDateTime now = OffsetDateTime.now();
        long hoursUntilStart = ChronoUnit.HOURS.between(now, appointment.getStartAt());
        if (hoursUntilStart < MIN_HOURS_BEFORE_START) {
            throw new BusinessException("TOO_LATE",
                    "Reprogrammation impossible à moins de 24 h du rendez-vous.");
        }

        OffsetDateTime newStart = request.getStartAt();
        OffsetDateTime newEnd = request.getEndAt() != null
                ? request.getEndAt()
                : newStart.plusHours(1);
        Long mechanicId = request.getMechanicId() != null
                ? request.getMechanicId()
                : appointment.getMechanicId();

        if (mechanicId != null
                && !garageClient.isMechanicQualified(
                appointment.getGarageId(), mechanicId, appointment.getServiceId())) {
            throw new BusinessException("MECHANIC_NOT_QUALIFIED",
                    "Le mécanicien n'est pas qualifié pour ce service.");
        }

        if (mechanicId != null
                && appointmentRepository.existsOverlappingSlot(mechanicId, id, newStart, newEnd)) {
            List<SlotAlternativeDto> alternatives = findAlternatives(appointment);
            throw new SlotTakenException(id, alternatives);
        }

        appointment.reschedule(newStart, newEnd, mechanicId, request.getChangedBy());
        Appointment saved = appointmentRepository.save(appointment);

        recordOutbox("APPOINTMENT_RESCHEDULED", saved.getId(),
                "{\"appointmentId\":\"" + saved.getId()
                        + "\",\"status\":\"PENDING\""
                        + ",\"startAt\":\"" + saved.getStartAt() + "\""
                        + ",\"endAt\":\"" + saved.getEndAt() + "\""
                        + ",\"rescheduleCount\":" + saved.getRescheduleCount()
                        + "}");
        return saved;
    }

    public List<SlotAlternativeDto> getAlternatives(UUID id) {
        Appointment appointment = getById(id);
        return findAlternatives(appointment);
    }

    private List<SlotAlternativeDto> findAlternatives(Appointment appointment) {
        OffsetDateTime from = appointment.getStartAt() != null
                ? appointment.getStartAt()
                : OffsetDateTime.now().plusDays(1);

        List<SlotAlternativeDto> proposed = garageClient.computeSlots(
                appointment.getGarageId(),
                appointment.getServiceId(),
                appointment.getMechanicId(),
                from,
                5);

        return proposed.stream()
                .filter(slot -> slot.getMechanicId() == null
                        || !appointmentRepository.existsOverlappingSlot(
                        slot.getMechanicId(),
                        appointment.getId(),
                        slot.getStartAt(),
                        slot.getEndAt()))
                .limit(3)
                .toList();
    }

    private void recordOutbox(String type, UUID aggregateId, String payload) {
        outboxEventRepository.save(OutboxEvent.builder()
                .type(type)
                .aggregateId(aggregateId)
                .payload(payload)
                .sentAt(null)
                .build());
    }
}
