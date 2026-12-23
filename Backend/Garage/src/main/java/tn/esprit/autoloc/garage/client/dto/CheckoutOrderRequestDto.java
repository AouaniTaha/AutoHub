package tn.esprit.autoloc.garage.client.dto;

import java.util.List;
import java.util.UUID;

/** Body of ORDER POST /api/orders/checkout (validated buyer, stock reservation, payment, saga). */
public record CheckoutOrderRequestDto(UUID buyerId, String paymentMethod, List<CheckoutItemRequestDto> items) {
}
