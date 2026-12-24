package tn.esprit.autoloc.garage.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tolerant reader for peer payloads: bare object or {@code {eventId, payload}} envelope. */
final class EventPayload {

    private EventPayload() {
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> parse(ObjectMapper mapper, String body) {
        try {
            Map<String, Object> parsed = mapper.readValue(body, Map.class);
            Object nested = parsed.get("payload");
            if (nested instanceof Map<?, ?> inner) {
                Map<String, Object> merged = new HashMap<>((Map<String, Object>) inner);
                merged.putIfAbsent("eventId", parsed.get("eventId"));
                return merged;
            }
            return parsed;
        } catch (Exception e) {
            throw new IllegalArgumentException("Unreadable event payload: " + body, e);
        }
    }

    static UUID uuid(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value.toString());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer asInt(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
