package tn.esprit.autoloc.garage.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Request body of PAYMENT POST /api/payments. */
public record PaymentRequestDto(
        Long orderId,
        UUID buyerId,
        BigDecimal amount,
        String currency,
        String method,
        String idempotencyKey,
        boolean simulateFailure,
        boolean deferProcessing) {
}
