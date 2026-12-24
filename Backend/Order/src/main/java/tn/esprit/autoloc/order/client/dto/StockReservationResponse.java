package tn.esprit.autoloc.order.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Aligne avec ReservationResponse(Long id, String orderId, Long annonceId, int quantite, StatutReservation statut) dans Listings.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class StockReservationResponse {

    private Long id;

    private String reservationId;

    private String orderId;

    @JsonAlias("listingId")
    private Long annonceId;

    @JsonAlias("reservedQuantity")
    private int quantite;

    @JsonAlias("status")
    private String statut;

    public String resolveReservationId() {
        if (id != null) {
            return String.valueOf(id);
        }
        return reservationId;
    }
}
