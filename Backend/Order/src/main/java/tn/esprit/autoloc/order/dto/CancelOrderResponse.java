package tn.esprit.autoloc.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.autoloc.order.client.dto.PaymentResponse;
import tn.esprit.autoloc.order.domain.entity.Order;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CancelOrderResponse {
    private Order order;
    private List<String> releasedReservations;
    private boolean refundTriggered;
    private PaymentResponse refundPayment;
    private String reason;
}
