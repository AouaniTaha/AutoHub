package tn.esprit.autoloc.garage.client.dto;

import java.util.List;

/** Response of ORDER POST /api/orders/checkout. sagaOutcome: COMPLETED | PAYMENT_PENDING | COMPENSATED_*. */
public record CheckoutOrderResponseDto(
        OrderDto order,
        PaymentDto payment,
        List<String> reservationIds,
        String sagaOutcome) {
}
