package tn.esprit.autoloc.vehicle.integration;

import java.math.BigDecimal;

public record OrderItemRequest(Long listingId, String titleSnapshot, String sellerId,
                              BigDecimal unitPrice, Integer quantity, String reservationId) {
}
