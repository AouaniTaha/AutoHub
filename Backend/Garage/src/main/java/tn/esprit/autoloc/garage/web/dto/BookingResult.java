package tn.esprit.autoloc.garage.web.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Outcome of a garage booking, after Vehicle and Appointment were consulted. */
public record BookingResult(
        UUID appointmentId,
        String garageId,
        String serviceId,
        Long vehicleId,
        String status,
        String brand,
        String model,
        String mechanicId,
        String startAt,
        String endAt,
        BigDecimal price) {
}
