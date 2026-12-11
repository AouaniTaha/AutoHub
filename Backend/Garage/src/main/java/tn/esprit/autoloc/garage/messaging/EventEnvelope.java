package tn.esprit.autoloc.garage.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Wire format shared by every AutoHub event. The payload stays a free-form map
 * so a producer can add fields without breaking older consumers.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventEnvelope(
        UUID eventId,
        String type,
        Instant occurredAt,
        Integer version,
        Map<String, Object> payload) {
}
