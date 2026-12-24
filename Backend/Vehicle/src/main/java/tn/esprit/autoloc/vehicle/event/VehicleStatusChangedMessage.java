package tn.esprit.autoloc.vehicle.event;

import tn.esprit.autoloc.vehicle.entity.VehicleStatus;

import java.time.Instant;
import java.util.UUID;

public record VehicleStatusChangedMessage(UUID eventId, Long vehicleId, Long ownerId,
                                          VehicleStatus previousStatus, VehicleStatus status,
                                          Instant changedAt) {
}
