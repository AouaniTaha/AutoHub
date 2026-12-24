package tn.esprit.autoloc.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.autoloc.order.client.dto.PaymentResponse;
import tn.esprit.autoloc.order.client.dto.UserDto;
import tn.esprit.autoloc.order.domain.entity.Order;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutOrderResponse {
    private Order order;
    private UserDto buyer;
    private PaymentResponse payment;
    private List<String> reservationIds;
    private String sagaOutcome;
}
