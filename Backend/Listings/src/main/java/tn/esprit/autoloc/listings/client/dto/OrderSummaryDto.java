package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

/** Resume d'une commande renvoye par Order. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderSummaryDto(
        @JsonAlias("id") String orderId,
        @JsonAlias("listingId") Long annonceId,
        String vehicleId,
        String status,
        LocalDateTime createdAt) {
}
