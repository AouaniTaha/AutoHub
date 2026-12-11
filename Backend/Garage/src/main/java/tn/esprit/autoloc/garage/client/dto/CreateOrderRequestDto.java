package tn.esprit.autoloc.garage.client.dto;

import java.util.List;
import java.util.UUID;

/** Body of ORDER POST /api/orders. */
public record CreateOrderRequestDto(UUID buyerId, List<OrderItemRequestDto> items) {
}
