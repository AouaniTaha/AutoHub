package tn.esprit.autoloc.garage.client.dto;

/** One item of ORDER POST /api/orders/checkout. */
public record CheckoutItemRequestDto(Long listingId, int quantity) {
}
