package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.listings.dto.ReservationResponse;
import tn.esprit.autoloc.listings.dto.ReserveRequest;
import tn.esprit.autoloc.listings.dto.UpdateQuantiteRequest;
import tn.esprit.autoloc.listings.entity.Reservation;
import tn.esprit.autoloc.listings.events.ReservationExpiredEvent;
import tn.esprit.autoloc.listings.enums.StatutReservation;
import tn.esprit.autoloc.listings.exception.ConflictException;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;
import tn.esprit.autoloc.listings.repository.ReservationRepository;

import java.time.Instant;

/**
 * Cycle de vie d'une reservation de stock :
 *
 *   RESERVED --confirm--> CONFIRMED --release--> RELEASED
 *   RESERVED --release--> RELEASED
 *
 * Chaque transition ajuste le stock de l'annonce par un UPDATE atomique conditionnel,
 * dans la meme transaction que le changement de statut (RG2 : stock jamais negatif).
 * confirm et release sont idempotents (un evenement rejoue ne change rien).
 */
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository repo;
    private final AnnonceRepository annonceRepo;
    private final StockAlertService stockAlerts;          // A3
    private final ApplicationEventPublisher events;       // A2

    // ---------- Create : POST /api/listings/{id}/reserve ----------

    @Transactional
    public ReservationResponse reserve(Long annonceId, ReserveRequest req) {
        // Idempotence : un meme orderId ne reserve jamais deux fois
        var existing = repo.findByOrderId(req.orderId());
        if (existing.isPresent()) {
            Reservation r = existing.get();
            if (!r.getAnnonce().getId().equals(annonceId) || r.getQuantite() != req.quantite()) {
                throw new ConflictException("DUPLICATE_ORDER",
                        "orderId " + req.orderId() + " est deja associe a une autre reservation");
            }
            return ReservationResponse.from(r);
        }

        if (!annonceRepo.existsById(annonceId)) {
            throw new ResourceNotFoundException("Annonce " + annonceId + " introuvable");
        }
        if (annonceRepo.reserveStock(annonceId, req.quantite()) == 0) {
            throw new ConflictException("INSUFFICIENT_STOCK",
                    "Stock insuffisant pour l'annonce " + annonceId + " (demande : " + req.quantite() + ")");
        }
        stockAlerts.afterStockMovement(annonceId, -req.quantite());   // A3

        Reservation r = new Reservation();
        r.setOrderId(req.orderId());
        r.setQuantite(req.quantite());
        r.setStatut(StatutReservation.RESERVED);
        r.setAnnonce(annonceRepo.getReferenceById(annonceId));
        return ReservationResponse.from(repo.save(r));
    }

    // ---------- Read ----------

    @Transactional(readOnly = true)
    public Page<ReservationResponse> search(String orderId, Long annonceId, StatutReservation statut,
                                            Pageable pageable) {
        return repo.search(orderId, annonceId, statut, pageable).map(ReservationResponse::from);
    }

    @Transactional(readOnly = true)
    public ReservationResponse findById(Long id) {
        return ReservationResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public ReservationResponse findByOrderId(String orderId) {
        return repo.findByOrderId(orderId)
                .map(ReservationResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation de la commande " + orderId + " introuvable"));
    }

    // ---------- Update ----------

    /** Modifie la quantite d'une reservation encore RESERVED et ajuste le stock de la difference. */
    @Transactional
    public ReservationResponse updateQuantite(Long id, UpdateQuantiteRequest req) {
        Reservation r = lock(id);
        requireStatus(r, "modifier", StatutReservation.RESERVED);

        Long annonceId = r.getAnnonce().getId();
        int delta = req.quantite() - r.getQuantite();
        if (delta > 0) {
            if (annonceRepo.reserveStock(annonceId, delta) == 0) {
                throw new ConflictException("INSUFFICIENT_STOCK",
                        "Stock insuffisant pour l'annonce " + annonceId + " (supplement demande : " + delta + ")");
            }
        } else if (delta < 0) {
            requireUpdated(annonceRepo.releaseStock(annonceId, -delta), annonceId);
        }
        if (delta != 0) {
            stockAlerts.afterStockMovement(annonceId, -delta);        // A3 : delta>0 retire du stock, delta<0 en rend
        }
        r.setQuantite(req.quantite());
        return ReservationResponse.from(r);
    }

    /** RESERVED -> CONFIRMED : la vente devient definitive (evenement OrderPaid). */
    @Transactional
    public ReservationResponse confirm(Long id) {
        Reservation r = lock(id);
        if (r.getStatut() == StatutReservation.CONFIRMED) {
            return ReservationResponse.from(r);               // rejeu : rien a faire
        }
        requireStatus(r, "confirmer", StatutReservation.RESERVED);

        Long annonceId = r.getAnnonce().getId();
        requireUpdated(annonceRepo.confirmStock(annonceId, r.getQuantite()), annonceId);
        r.setStatut(StatutReservation.CONFIRMED);
        return ReservationResponse.from(r);
    }

    /** RESERVED ou CONFIRMED -> RELEASED : le stock est rendu (evenement OrderCancelled). */
    @Transactional
    public ReservationResponse release(Long id) {
        Reservation r = lock(id);
        if (r.getStatut() == StatutReservation.RELEASED) {
            return ReservationResponse.from(r);               // rejeu : rien a faire
        }
        giveBackStock(r);
        r.setStatut(StatutReservation.RELEASED);
        return ReservationResponse.from(r);
    }

    // ---------- A1 : actions pilotees par les evenements de commande (RabbitMQ) ----------

    /** Evenement OrderPaid : confirme la reservation de la commande. Idempotent. */
    @Transactional
    public ReservationResponse confirmByOrderId(String orderId) {
        return confirm(idOfOrder(orderId));
    }

    /** Evenement OrderCancelled : libere la reservation de la commande. Idempotent. */
    @Transactional
    public ReservationResponse releaseByOrderId(String orderId) {
        return release(idOfOrder(orderId));
    }

    private Long idOfOrder(String orderId) {
        return repo.findByOrderId(orderId)
                .map(Reservation::getId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation de la commande " + orderId + " introuvable"));
    }

    // ---------- A2 : expiration automatique ----------

    /**
     * Libere une reservation restee RESERVED trop longtemps et previent Order (evenement ReservationExpired).
     * Le verrou pessimiste + la relecture du statut rendent l'operation sure meme si deux instances
     * du service (ex: profil instance2) lancent le job en meme temps, ou si le paiement arrive entre-temps.
     *
     * @return true si la reservation a bien ete expiree, false si elle n'etait plus RESERVED
     */
    @Transactional
    public boolean expire(Long id) {
        Reservation r = repo.findByIdForUpdate(id).orElse(null);
        if (r == null || r.getStatut() != StatutReservation.RESERVED) {
            return false;
        }
        giveBackStock(r);
        r.setStatut(StatutReservation.RELEASED);
        events.publishEvent(new ReservationExpiredEvent(
                r.getOrderId(), r.getAnnonce().getId(), r.getQuantite(), Instant.now()));
        return true;
    }

    // ---------- Delete ----------

    /**
     * RESERVED : le stock est d'abord rendu, puis la reservation est supprimee.
     * RELEASED : suppression simple.
     * CONFIRMED : refuse (vente definitive, il faut d'abord la liberer).
     */
    @Transactional
    public void delete(Long id) {
        Reservation r = lock(id);
        if (r.getStatut() == StatutReservation.CONFIRMED) {
            throw new ConflictException("INVALID_STATUS",
                    "Reservation " + id + " CONFIRMED : liberez-la (release) avant de la supprimer");
        }
        if (r.getStatut() == StatutReservation.RESERVED) {
            giveBackStock(r);
        }
        repo.delete(r);
    }

    // ---------- Helpers ----------

    private void giveBackStock(Reservation r) {
        Long annonceId = r.getAnnonce().getId();
        if (r.getStatut() == StatutReservation.RESERVED) {
            requireUpdated(annonceRepo.releaseStock(annonceId, r.getQuantite()), annonceId);
        } else {                                              // CONFIRMED : deja sorti de stockReserve
            requireUpdated(annonceRepo.restock(annonceId, r.getQuantite()), annonceId);
        }
        stockAlerts.afterStockMovement(annonceId, r.getQuantite());   // A3 : le stock augmente de la quantite rendue
    }

    private Reservation find(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation " + id + " introuvable"));
    }

    private Reservation lock(Long id) {
        return repo.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation " + id + " introuvable"));
    }

    private void requireStatus(Reservation r, String action, StatutReservation expected) {
        if (r.getStatut() != expected) {
            throw new ConflictException("INVALID_STATUS",
                    "Impossible de " + action + " la reservation " + r.getId()
                            + " : statut " + r.getStatut() + " (attendu : " + expected + ")");
        }
    }

    // 0 ligne modifiee = stock de l'annonce incoherent avec la reservation : on annule la transaction
    private void requireUpdated(int rows, Long annonceId) {
        if (rows == 0) {
            throw new ConflictException("STOCK_INCONSISTENT",
                    "Stock de l'annonce " + annonceId + " incoherent avec la reservation");
        }
    }
}
