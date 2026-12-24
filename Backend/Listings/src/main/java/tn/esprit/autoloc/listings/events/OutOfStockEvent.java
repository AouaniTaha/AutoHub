package tn.esprit.autoloc.listings.events;

import com.fasterxml.jackson.annotation.JsonIgnore;

/** A3 : rupture de stock, l'annonce est masquee des recherches. Consomme par Notification. */
public record OutOfStockEvent(Long annonceId, String titre, String sellerId) implements ListingsEvent {

    public static final String KEY = "listings.stock.out";

    @Override
    @JsonIgnore
    public String routingKey() {
        return KEY;
    }
}
