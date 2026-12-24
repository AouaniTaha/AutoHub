package tn.esprit.autoloc.listings.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Message recu quand une commande est annulee (champ "orderId" publie par Order).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderCancelledEvent(String orderId) {
}
