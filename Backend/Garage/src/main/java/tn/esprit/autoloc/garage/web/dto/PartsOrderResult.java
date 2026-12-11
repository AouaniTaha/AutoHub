package tn.esprit.autoloc.garage.web.dto;

import java.math.BigDecimal;

/** Outcome of a garage-initiated parts purchase, after Vehicle and Order were consulted. */
public record PartsOrderResult(
        Long partsOrderId,
        String garageId,
        Long vehicleId,
        String brand,
        String model,
        Long orderId,
        String orderStatus,
        String titleSnapshot,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal totalAmount,
        String status,
        String failureReason) {
}
