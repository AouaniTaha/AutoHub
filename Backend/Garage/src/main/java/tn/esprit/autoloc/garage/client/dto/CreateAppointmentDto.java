package tn.esprit.autoloc.garage.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Body of APPOINTMENT POST /api/appointments. */
public record CreateAppointmentDto(
        UUID customerId,
        Long vehicleId,
        Long garageId,
        UUID garageOwnerId,
        Long serviceId,
        String serviceName,
        BigDecimal price,
        Long mechanicId,
        String startAt,
        String endAt,
        boolean vehicleVerified,
        VehicleSnapshotDto vehicleSnapshot) {

    public record VehicleSnapshotDto(String brand, String model, Integer vehicleYear) {
    }
}
