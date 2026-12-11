package tn.esprit.autoloc.garage.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Item of ORDER POST /api/orders. */
public record OrderItemRequestDto(
        Long listingId,
        String titleSnapshot,
        UUID sellerId,
        BigDecimal unitPrice,
        int quantity) {
}
