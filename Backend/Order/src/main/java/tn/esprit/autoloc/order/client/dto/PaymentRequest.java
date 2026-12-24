package tn.esprit.autoloc.order.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Aligne avec PaymentRequest dans le microservice PAYMENT :
 * orderId, buyerId, amount, currency, method, idempotencyKey, simulateFailure, deferProcessing
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRequest {
    private Long orderId;
    private UUID buyerId;
    private BigDecimal amount;
    @Builder.Default
    private String currency = "TND";
    private String method;
    private String idempotencyKey;
    @Builder.Default
    private boolean simulateFailure = false;
    @Builder.Default
    private boolean deferProcessing = false;
}
