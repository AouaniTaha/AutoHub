package tn.esprit.autoloc.user.event;

import java.time.Instant;
import java.util.UUID;

public record UserReputationUpdatedMessage(UUID eventId, Long userId, String userUuid,
                                           Double newRating, Integer totalSales, Instant timestamp) {
}
