package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/** Reponse de GET /api/orders/buyer/{buyerId}/summary sur Order. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderBuyerSummaryDto(
        long totalOrders,
        List<OrderSummaryDto> orders) {
}
