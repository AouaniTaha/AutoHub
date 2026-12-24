package tn.esprit.autoloc.order.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Aligne avec OrderPaymentStatus dans PAYMENT :
 * GET /api/payments/orders/{orderId}/status -> { orderId, status, paymentId, amount }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderPaymentStatusDto {
    private Long orderId;
    private String status;
    private Long paymentId;
    private BigDecimal amount;
}
