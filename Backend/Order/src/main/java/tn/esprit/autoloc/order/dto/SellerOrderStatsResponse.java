package tn.esprit.autoloc.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Aligne avec SellerOrderStatsDto attendu par Listings (GET /api/orders/stats/seller/{sellerId}).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SellerOrderStatsResponse {
    private String sellerId;
    private long totalSales;
    private long cancelledOrders;
}
