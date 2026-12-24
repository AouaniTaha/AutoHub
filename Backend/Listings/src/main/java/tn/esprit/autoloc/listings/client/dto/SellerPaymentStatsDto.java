package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Reponse du microservice Payment pour la fiabilite financiere d'un vendeur.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SellerPaymentStatsDto(
        long completedPayments,
        long disputedPayments,
        boolean payoutVerified) {
}
