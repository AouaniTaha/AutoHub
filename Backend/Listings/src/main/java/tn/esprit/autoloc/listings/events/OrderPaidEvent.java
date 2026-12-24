package tn.esprit.autoloc.listings.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Message recu quand une commande est payee (champ "orderId" publie par Order).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderPaidEvent(String orderId) {
}
