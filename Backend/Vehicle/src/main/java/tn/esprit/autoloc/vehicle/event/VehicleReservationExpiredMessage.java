package tn.esprit.autoloc.vehicle.event;

import java.time.Instant;
import java.util.UUID;

public record VehicleReservationExpiredMessage(UUID eventId, Long vehicleId, Long orderId,
                                               Long ownerId, Instant expiredAt) {
}
