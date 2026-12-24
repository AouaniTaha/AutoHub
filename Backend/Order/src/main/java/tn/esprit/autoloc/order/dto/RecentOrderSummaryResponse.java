package tn.esprit.autoloc.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.autoloc.order.domain.enums.OrderStatus;

import java.time.LocalDateTime;

/**
 * Aligne avec OrderSummaryDto attendu par Listings (GET /api/orders/recent).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecentOrderSummaryResponse {
    private Long id;
    private Long orderId;
    private Long listingId;
    private Long annonceId;
    private OrderStatus status;
    private LocalDateTime createdAt;
}
