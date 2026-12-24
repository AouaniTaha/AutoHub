package tn.esprit.autoloc.user.event;

import java.time.Instant;
import java.util.UUID;

public record UserSuspendedEvent(UUID eventId, Long userId, String userUuid, String reason, Instant timestamp) {
    public UserSuspendedMessage toMessage() {
        return new UserSuspendedMessage(eventId, userId, userUuid, reason, timestamp);
    }
}

