package tn.esprit.autoloc.user.event;

import java.time.Instant;
import java.util.UUID;

public record UserSuspendedMessage(UUID eventId, Long userId, String userUuid, String reason, Instant timestamp) {
}
