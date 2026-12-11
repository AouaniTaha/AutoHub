package tn.esprit.autoloc.garage.web.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Outcome of a garage service prepayment, after Vehicle + Payment were consulted. */
public record PrepaymentResult(
        Long prepaymentId,
        String garageId,
        String serviceId,
        Long vehicleId,
        UUID buyerId,
        BigDecimal amount,
        String currency,
        String method,
        String status,
        Long paymentId,
        String brand,
        String model,
        String failureReason,
        boolean replayed) {
}
