package tn.esprit.autoloc.order.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Aligne avec ReserveRequest(String orderId, int quantite) dans Listings.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockReservationRequest {
    private String orderId;
    private int quantite;
}
