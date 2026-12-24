package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.listings.client.DummyUserDirectory;
import tn.esprit.autoloc.listings.client.OrderGateway;
import tn.esprit.autoloc.listings.client.dto.OrderSummaryDto;
import tn.esprit.autoloc.listings.dto.BuyerOrdersSummaryResponse;
import tn.esprit.autoloc.listings.dto.BuyerOrdersSummaryResponse.BuyerOrderReservationItem;
import tn.esprit.autoloc.listings.entity.Reservation;
import tn.esprit.autoloc.listings.enums.StatutReservation;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.repository.ReservationRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resume synchrone des commandes d'un acheteur (Listings -> Order, avec donnees utilisateur factices) :
 * recupere les commandes de l'acheteur dans Order et compte ses reservations par statut (RESERVED, CONFIRMED, RELEASED).
 */
@Service
@RequiredArgsConstructor
public class BuyerOrdersSummaryService {

    private final DummyUserDirectory users;
    private final OrderGateway orders;
    private final ReservationRepository reservationRepo;

    @Transactional(readOnly = true)
    public BuyerOrdersSummaryResponse summarize(String buyerId) {
        users.find(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("Acheteur " + buyerId + " introuvable"));

        List<OrderSummaryDto> buyerOrders = orders.buyerOrders(buyerId);
        Map<String, OrderSummaryDto> uniqueOrders = new LinkedHashMap<>();
        for (OrderSummaryDto o : buyerOrders) {
            if (o.orderId() != null && !o.orderId().isBlank()) {
                uniqueOrders.putIfAbsent(o.orderId(), o);
            }
        }

        Map<String, Reservation> byOrderId = uniqueOrders.isEmpty()
                ? Map.of()
                : reservationRepo.findByOrderIdIn(uniqueOrders.keySet()).stream()
                        .collect(Collectors.toMap(Reservation::getOrderId, Function.identity(), (a, b) -> a));

        long reserved = 0;
        long confirmed = 0;
        long released = 0;
        long withoutReservation = 0;
        List<BuyerOrderReservationItem> details = new ArrayList<>();

        for (OrderSummaryDto o : uniqueOrders.values()) {
            Reservation r = byOrderId.get(o.orderId());
            if (r == null) {
                withoutReservation++;
                details.add(new BuyerOrderReservationItem(o.orderId(), o.annonceId(), null, null));
                continue;
            }
            StatutReservation statut = r.getStatut();
            if (statut == StatutReservation.RESERVED) {
                reserved++;
            } else if (statut == StatutReservation.CONFIRMED) {
                confirmed++;
            } else if (statut == StatutReservation.RELEASED) {
                released++;
            }
            Long annonceId = r.getAnnonce() != null ? r.getAnnonce().getId() : o.annonceId();
            details.add(new BuyerOrderReservationItem(o.orderId(), annonceId, statut, r.getQuantite()));
        }

        long total = uniqueOrders.size();
        return new BuyerOrdersSummaryResponse(
                buyerId, total, reserved, confirmed, released, withoutReservation, details);
    }
}
