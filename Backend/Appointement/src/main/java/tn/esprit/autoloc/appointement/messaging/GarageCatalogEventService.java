package tn.esprit.autoloc.appointement.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentStatus;
import tn.esprit.autoloc.appointement.model.ProcessedEvent;
import tn.esprit.autoloc.appointement.repository.AppointmentRepository;
import tn.esprit.autoloc.appointement.repository.ProcessedEventRepository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Métier asynchrone 2 : réagit aux changements de tarif/durée publiés par GARAGE
 * (exchange autohub.events, routing key garage.service.updated).
 *
 * Règles métier :
 *  - Idempotence via processed_events(eventId).
 *  - Seuls les rendez-vous PENDING sont ajustés (les CONFIRMED/COMPLETED gardent leur tarif figé).
 *  - Si la nouvelle durée provoque un chevauchement, endAt n'est pas écrasé et une alerte est posée.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GarageCatalogEventService {

    private static final String EVENT_TYPE = "GARAGE_SERVICE_UPDATED";

    private final AppointmentRepository appointmentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxRecorder outboxRecorder;
    private final ObjectMapper objectMapper;

    @Transactional
    public int handleServiceUpdated(String rawMessage) {
        JsonNode root = readJson(rawMessage);
        UUID eventId = parseUuid(textOrNull(root, "eventId"));
        if (eventId != null && processedEventRepository.existsById(eventId)) {
            log.debug("Événement {} {} déjà traité, ignoré.", EVENT_TYPE, eventId);
            return 0;
        }

        // GARAGE enveloppe ses événements dans EventEnvelope { eventId, payload: {...} }
        JsonNode data = root.has("payload") && root.get("payload").isObject() ? root.get("payload") : root;

        Long garageId = parseLongOrNull(data, "garageId");
        Long serviceId = parseLongOrNull(data, "serviceId");
        String serviceName = firstNonBlank(textOrNull(data, "nom"), textOrNull(data, "serviceName"));
        String serviceTypeCode = textOrNull(data, "serviceTypeCode");
        BigDecimal newPrice = parseDecimalOrNull(data, "newPrice");
        Integer newDurationMin = parseIntOrNull(data, "newDurationMin");

        List<Appointment> candidates = findImpactedPendingAppointments(garageId, serviceId, serviceName, serviceTypeCode);
        int updatedCount = 0;

        for (Appointment appointment : candidates) {
            boolean changed = false;
            boolean durationConflict = false;
            StringBuilder note = new StringBuilder();

            if (newPrice != null && (appointment.getPrice() == null || appointment.getPrice().compareTo(newPrice) != 0)) {
                BigDecimal oldPrice = appointment.getPrice();
                appointment.setPrice(newPrice);
                note.append("Tarif mis à jour par le garage (").append(oldPrice).append(" -> ").append(newPrice).append(")");
                changed = true;
            }

            if (newDurationMin != null && newDurationMin > 0 && appointment.getStartAt() != null) {
                OffsetDateTime proposedEnd = appointment.getStartAt().plusMinutes(newDurationMin);
                if (!proposedEnd.equals(appointment.getEndAt())) {
                    boolean overlaps = appointment.getMechanicId() != null
                            && appointmentRepository.existsOverlappingSlot(
                            appointment.getMechanicId(), appointment.getId(), appointment.getStartAt(), proposedEnd);
                    if (overlaps) {
                        durationConflict = true;
                        appendNote(note, "Conflit détecté suite au changement de durée (" + newDurationMin + " min)");
                        changed = true;
                    } else {
                        appointment.setEndAt(proposedEnd);
                        appendNote(note, "Durée mise à jour (" + newDurationMin + " min)");
                        changed = true;
                    }
                }
            }

            if (changed) {
                appointment.setNotice(note.toString());
                appointment.addHistory(appointment.getStatus(), null);
                Appointment saved = appointmentRepository.save(appointment);
                outboxRecorder.record(
                        durationConflict ? "APPOINTMENT_DURATION_CONFLICT" : "APPOINTMENT_PRICE_UPDATED",
                        saved,
                        note.toString());
                updatedCount++;
            }
        }

        if (eventId != null) {
            processedEventRepository.save(ProcessedEvent.builder()
                    .eventId(eventId)
                    .eventType(EVENT_TYPE)
                    .processedAt(OffsetDateTime.now())
                    .build());
        }

        log.info("{} traité (eventId={}) : {} rendez-vous PENDING mis à jour.", EVENT_TYPE, eventId, updatedCount);
        return updatedCount;
    }

    private List<Appointment> findImpactedPendingAppointments(Long garageId,
                                                              Long serviceId,
                                                              String serviceName,
                                                              String serviceTypeCode) {
        if (garageId != null) {
            return appointmentRepository.findByStatusAndGarageId(AppointmentStatus.PENDING, garageId).stream()
                    .filter(a -> matchesService(a, serviceId, serviceName, serviceTypeCode))
                    .toList();
        }
        String lookup = firstNonBlank(serviceName, serviceTypeCode);
        if (lookup != null) {
            return appointmentRepository.findByStatusAndServiceNameIgnoreCase(AppointmentStatus.PENDING, lookup);
        }
        return List.of();
    }

    private boolean matchesService(Appointment a, Long serviceId, String serviceName, String serviceTypeCode) {
        if (serviceId != null && serviceId.equals(a.getServiceId())) {
            return true;
        }
        if (serviceName != null && a.getServiceName() != null
                && a.getServiceName().equalsIgnoreCase(serviceName)) {
            return true;
        }
        return serviceTypeCode != null && a.getServiceName() != null
                && a.getServiceName().equalsIgnoreCase(serviceTypeCode);
    }

    private void appendNote(StringBuilder note, String text) {
        if (note.length() > 0) {
            note.append(" ; ");
        }
        note.append(text);
    }

    private JsonNode readJson(String raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Payload JSON invalide pour " + EVENT_TYPE + " : " + raw, ex);
        }
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child != null && !child.isNull() && !child.asText().isBlank()) ? child.asText() : null;
    }

    private String firstNonBlank(String a, String b) {
        return a != null ? a : b;
    }

    private UUID parseUuid(String value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private Long parseLongOrNull(JsonNode node, String field) {
        String text = textOrNull(node, field);
        if (text == null) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            // Ex. UUID renvoyé par GARAGE tant que les IDs ne sont pas unifiés
            return null;
        }
    }

    private BigDecimal parseDecimalOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        try {
            return new BigDecimal(child.asText());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer parseIntOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        try {
            return child.isInt() ? child.intValue() : Integer.parseInt(child.asText());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
