package tn.esprit.autoloc.vehicle.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RemotePaymentDto(Long id, Long orderId, String buyerId, Double amount,
                               String currency, String method, String status, String failureReason,
                               String idempotencyKey, String createdAt, Double refundedAmount,
                               String refundedAt) {
}
