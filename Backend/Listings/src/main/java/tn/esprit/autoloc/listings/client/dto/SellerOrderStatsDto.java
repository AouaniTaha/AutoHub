package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Statistiques d'un vendeur calculees par Order.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SellerOrderStatsDto(
        long totalSales,        // commandes livrees / payees pour ce vendeur
        long cancelledOrders) { // commandes annulees pour ce vendeur
}
