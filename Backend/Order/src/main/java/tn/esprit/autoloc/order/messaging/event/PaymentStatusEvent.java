package tn.esprit.autoloc.order.messaging.event;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Evenement asynchrone recu depuis le microservice PAYMENT
 * (routing keys: payment.completed, payment.failed, payment.refunded).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentStatusEvent {

    @JsonAlias("id")
    private Long paymentId;

    private Long orderId;

    private BigDecimal amount;

    private String method;

    /**
     * Ex: SUCCESS / PAID / COMPLETED / FAILED / REFUNDED
     */
    private String status;

    private String failureReason;

    private LocalDateTime occurredAt;
}
