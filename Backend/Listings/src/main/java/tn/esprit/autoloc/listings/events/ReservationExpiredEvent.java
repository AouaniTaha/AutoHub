package tn.esprit.autoloc.listings.events;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.Instant;

/** A2 : une reservation non payee a expire et son stock a ete rendu. Consomme par Order (annulation). */
public record ReservationExpiredEvent(String orderId, Long annonceId, int quantite, Instant expiredAt)
        implements ListingsEvent {

    public static final String KEY = "listings.reservation.expired";

    @Override
    @JsonIgnore
    public String routingKey() {
        return KEY;
    }
}
