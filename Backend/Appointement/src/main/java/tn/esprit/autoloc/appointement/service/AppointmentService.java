package tn.esprit.autoloc.appointement.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.model.*;
import tn.esprit.autoloc.appointement.repository.AppointmentHistoryRepository;
import tn.esprit.autoloc.appointement.repository.AppointmentRepository;
import tn.esprit.autoloc.appointement.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final AppointmentHistoryRepository historyRepository;
    private final OutboxEventRepository outboxEventRepository;

    @Transactional
    public Appointment book(AppointmentRequest request) {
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
                .endAt(request.getEndAt())
                .vehicleVerified(request.isVehicleVerified())
                .vehicleSnapshot(request.getVehicleSnapshot())
                .status(AppointmentStatus.PENDING)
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

    private void recordOutbox(String type, UUID aggregateId, String payload) {
        outboxEventRepository.save(OutboxEvent.builder()
                .type(type)
                .aggregateId(aggregateId)
                .payload(payload)
                .sentAt(OffsetDateTime.now())
                .build());
    }
}
