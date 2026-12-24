package tn.esprit.autoloc.appointement.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.OutboxEvent;
import tn.esprit.autoloc.appointement.repository.OutboxEventRepository;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Enregistre de façon transactionnelle un événement JSON enrichi dans outbox_events.
 */
@Component
@RequiredArgsConstructor
public class OutboxRecorder {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxEvent record(String type, Appointment appointment, String reason) {
        UUID eventId = UUID.randomUUID();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventId", eventId);
        body.put("type", type);
        body.put("appointmentId", appointment.getId());
        body.put("garageId", appointment.getGarageId());
        body.put("vehicleId", appointment.getVehicleId());
        body.put("mechanicId", appointment.getMechanicId());
        body.put("serviceId", appointment.getServiceId());
        body.put("serviceName", appointment.getServiceName());
        body.put("orderId", appointment.getOrderId());
        body.put("partsStatus", appointment.getPartsStatus() != null ? appointment.getPartsStatus().name() : null);
        body.put("startAt", appointment.getStartAt());
        body.put("endAt", appointment.getEndAt());
        body.put("price", appointment.getPrice());
        body.put("status", appointment.getStatus() != null ? appointment.getStatus().name() : null);
        body.put("rescheduleCount", appointment.getRescheduleCount());
        if (reason != null) {
            body.put("reason", reason);
        }

        String payload;
        try {
            payload = objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Impossible de sérialiser l'événement outbox " + type, ex);
        }

        return outboxEventRepository.save(OutboxEvent.builder()
                .eventId(eventId)
                .type(type)
                .aggregateId(appointment.getId())
                .payload(payload)
                .sentAt(null)
                .build());
    }
}
