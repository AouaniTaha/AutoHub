package tn.esprit.autoloc.order.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentResponse {
    private Long id;
    private Long orderId;
    private UUID buyerId;
    private BigDecimal amount;
    private String currency;
    private String method;
    private String status;
    private String idempotencyKey;
    private String failureReason;
    private BigDecimal refundedAmount;
}
