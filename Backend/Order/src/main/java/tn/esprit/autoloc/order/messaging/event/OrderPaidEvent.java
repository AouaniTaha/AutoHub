package tn.esprit.autoloc.order.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderPaidEvent {
    private Long orderId;
    private UUID buyerId;
    private BigDecimal totalAmount;
    private String paymentMethod;
    private int itemCount;
    private LocalDateTime occurredAt;
}
