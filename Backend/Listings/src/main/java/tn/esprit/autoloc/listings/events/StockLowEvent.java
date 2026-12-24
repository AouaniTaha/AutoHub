package tn.esprit.autoloc.listings.events;

import com.fasterxml.jackson.annotation.JsonIgnore;

/** A3 : le stock d'une annonce vient de passer sous le seuil. Consomme par Notification (alerte vendeur). */
public record StockLowEvent(Long annonceId, String titre, String sellerId, int stock, int seuil)
        implements ListingsEvent {

    public static final String KEY = "listings.stock.low";

    @Override
    @JsonIgnore
    public String routingKey() {
        return KEY;
    }
}
