package tn.esprit.autoloc.listings.dto;

import tn.esprit.autoloc.listings.entity.Reservation;
import tn.esprit.autoloc.listings.enums.StatutReservation;

// L'annonce est @JsonIgnore dans l'entite : on expose donc son identifiant ici
public record ReservationResponse(
        Long id,
        String orderId,
        Long annonceId,
        int quantite,
        StatutReservation statut) {

    public static ReservationResponse from(Reservation r) {
        return new ReservationResponse(r.getId(), r.getOrderId(), r.getAnnonce().getId(),
                r.getQuantite(), r.getStatut());
    }
}
