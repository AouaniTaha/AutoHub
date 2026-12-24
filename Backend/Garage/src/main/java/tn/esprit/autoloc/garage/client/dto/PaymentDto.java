package tn.esprit.autoloc.garage.client.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Response of PAYMENT POST /api/payments. */
public record PaymentDto(
        Long id,
        Long orderId,
        UUID buyerId,
        BigDecimal amount,
        String currency,
        String method,
        String status,
        String failureReason,
        String idempotencyKey,
        Instant createdAt) {
}
