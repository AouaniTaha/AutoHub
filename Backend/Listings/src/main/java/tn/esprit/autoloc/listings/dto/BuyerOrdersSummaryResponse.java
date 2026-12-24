package tn.esprit.autoloc.listings.dto;

import tn.esprit.autoloc.listings.enums.StatutReservation;

import java.util.List;

public record BuyerOrdersSummaryResponse(
        String buyerId,
        long totalOrders,
        long reservedCount,
        long confirmedCount,
        long releasedCount,
        long withoutReservationCount,
        List<BuyerOrderReservationItem> details) {

    public record BuyerOrderReservationItem(
            String orderId,
            Long annonceId,
            StatutReservation reservationStatut,
            Integer quantite) {
    }
}
