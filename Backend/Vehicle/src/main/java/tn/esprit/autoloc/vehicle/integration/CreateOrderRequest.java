package tn.esprit.autoloc.vehicle.integration;

import java.util.List;

public record CreateOrderRequest(String buyerId, List<OrderItemRequest> items) {
}
