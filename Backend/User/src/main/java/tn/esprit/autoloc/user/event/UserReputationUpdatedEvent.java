package tn.esprit.autoloc.user.event;

import java.time.Instant;
import java.util.UUID;

public record UserReputationUpdatedEvent(UUID eventId, Long userId, String userUuid,
                                        Double newRating, Integer totalSales, Instant timestamp) {
    public UserReputationUpdatedMessage toMessage() {
        return new UserReputationUpdatedMessage(eventId, userId, userUuid, newRating, totalSales, timestamp);
    }
}

