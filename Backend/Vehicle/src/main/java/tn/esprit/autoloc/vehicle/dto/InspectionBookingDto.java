package tn.esprit.autoloc.vehicle.dto;

import java.time.LocalDateTime;

public record InspectionBookingDto(Long vehicleId, String appointmentId, String garageId,
                                   String garageName, LocalDateTime scheduledAt,
                                   Long ownerId, String ownerName, String ownerEmail,
                                   String ownerPhone, String status) {
}
