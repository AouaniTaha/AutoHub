package tn.esprit.autoloc.order.messaging.event;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Compatible avec les evenements publies par Listings :
 * - OutOfStockEvent(annonceId, titre, sellerId) -> availableStock=0, active=false
 * - StockLowEvent(annonceId, titre, sellerId, stock, seuil)
 * - BackInStockEvent(annonceId, titre, stock, buyerIds)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ListingChangedEvent {

    @JsonAlias("annonceId")
    private Long listingId;

    private String titre;

    @JsonAlias("stock")
    private int availableStock;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime changedAt;
}
