package tn.esprit.autoloc.vehicle.integration;

import java.math.BigDecimal;

public record PaymentRequest(Long orderId, String buyerId, BigDecimal amount, String currency,
                             String method, String idempotencyKey, Boolean simulateFailure,
                             Boolean deferProcessing) {
}
