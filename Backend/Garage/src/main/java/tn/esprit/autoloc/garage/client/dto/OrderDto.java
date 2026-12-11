package tn.esprit.autoloc.garage.client.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Response of ORDER POST /api/orders and GET /api/orders/{id}.
 * {@code createdAt} is kept as a String: ORDER emits a local date-time without an
 * offset ("2026-12-10T18:21:58.8006257"), which java.time.Instant rejects.
 */
public record OrderDto(
        Long id,
        UUID buyerId,
        BigDecimal totalAmount,
        String status,
        String createdAt,
        List<OrderItemDto> items) {

    public record OrderItemDto(
            Long id,
            Long listingId,
            String titleSnapshot,
            UUID sellerId,
            BigDecimal unitPrice,
            Integer quantity,
            String reservationId) {
    }
}
