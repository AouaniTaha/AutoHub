package tn.esprit.autoloc.appointement.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.PartsStatus;
import tn.esprit.autoloc.appointement.model.ProcessedEvent;
import tn.esprit.autoloc.appointement.repository.AppointmentRepository;
import tn.esprit.autoloc.appointement.repository.ProcessedEventRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Métier asynchrone 3 : réagit aux événements de commande de pièces publiés par ORDER
 * (exchange autohub.order.exchange, routing keys order.paid et order.cancelled).
 *
 * Règles métier :
 *  - Idempotence via processed_events(eventId) et par état partsStatus.
 *  - order.paid      -> partsStatus = READY + historique + événement outbox APPOINTMENT_PARTS_READY.
 *  - order.cancelled -> partsStatus = ORDER_CANCELLED + motif + historique + APPOINTMENT_PARTS_CANCELLED.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderEventService {

    private final AppointmentRepository appointmentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxRecorder outboxRecorder;
    private final ObjectMapper objectMapper;

    @Transactional
    public int handleOrderPaid(String rawMessage, String headerMessageId) {
        return handle(rawMessage, headerMessageId, "ORDER_PAID", PartsStatus.READY, "APPOINTMENT_PARTS_READY",
                "Pièces payées et prêtes pour le rendez-vous");
    }

    @Transactional
    public int handleOrderCancelled(String rawMessage, String headerMessageId) {
        return handle(rawMessage, headerMessageId, "ORDER_CANCELLED", PartsStatus.ORDER_CANCELLED,
                "APPOINTMENT_PARTS_CANCELLED", "Commande de pièces annulée");
    }

    private int handle(String rawMessage,
                       String headerMessageId,
                       String eventType,
                       PartsStatus targetStatus,
                       String outboxType,
                       String defaultNotice) {
        JsonNode root = readJson(rawMessage, eventType);
        UUID eventId = firstValidUuid(textOrNull(root, "eventId"), headerMessageId);
        if (eventId != null && processedEventRepository.existsById(eventId)) {
            log.debug("Événement {} {} déjà traité, ignoré.", eventType, eventId);
            return 0;
        }

        Long orderId = parseLongOrNull(root, "orderId");
        if (orderId == null) {
            throw new IllegalArgumentException(eventType + " sans orderId : " + rawMessage);
        }

        String reason = textOrNull(root, "reason");
        String notice = reason != null ? defaultNotice + " : " + reason : defaultNotice;

        List<Appointment> appointments = appointmentRepository.findByOrderId(orderId);
        int updated = 0;

        for (Appointment appointment : appointments) {
            if (appointment.getPartsStatus() == targetStatus) {
                continue;
            }
            appointment.setPartsStatus(targetStatus);
            appointment.setNotice(notice);
            appointment.addHistory(appointment.getStatus(), null);
            Appointment saved = appointmentRepository.save(appointment);
            outboxRecorder.record(outboxType, saved, reason);
            updated++;
        }

        if (eventId != null) {
            processedEventRepository.save(ProcessedEvent.builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .processedAt(OffsetDateTime.now())
                    .build());
        }

        log.info("{} traité (orderId={}, eventId={}) : {} rendez-vous mis à jour.", eventType, orderId, eventId, updated);
        return updated;
    }

    private JsonNode readJson(String raw, String eventType) {
        try {
            return objectMapper.readTree(raw);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Payload JSON invalide pour " + eventType + " : " + raw, ex);
        }
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child != null && !child.isNull() && !child.asText().isBlank()) ? child.asText() : null;
    }

    private Long parseLongOrNull(JsonNode node, String field) {
        String text = textOrNull(node, field);
        if (text == null) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private UUID firstValidUuid(String first, String second) {
        UUID parsed = parseUuid(first);
        return parsed != null ? parsed : parseUuid(second);
    }

    private UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
