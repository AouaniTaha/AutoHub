package tn.esprit.autoloc.listings.events;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;

/** A3 : l'annonce est de nouveau disponible ; buyerIds = acheteurs qui avaient demande une alerte. */
public record BackInStockEvent(Long annonceId, String titre, int stock, List<String> buyerIds)
        implements ListingsEvent {

    public static final String KEY = "listings.stock.back";

    @Override
    @JsonIgnore
    public String routingKey() {
        return KEY;
    }
}
