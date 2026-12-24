package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.listings.client.DummyUserDirectory;
import tn.esprit.autoloc.listings.client.dto.UserDto;
import tn.esprit.autoloc.listings.config.ListingsProperties;
import tn.esprit.autoloc.listings.dto.StockAlertResponse;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.entity.StockAlert;
import tn.esprit.autoloc.listings.events.BackInStockEvent;
import tn.esprit.autoloc.listings.events.OutOfStockEvent;
import tn.esprit.autoloc.listings.events.StockLowEvent;
import tn.esprit.autoloc.listings.exception.ConflictException;
import tn.esprit.autoloc.listings.exception.ForbiddenOperationException;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;
import tn.esprit.autoloc.listings.repository.StockAlertRepository;

import java.util.List;

/**
 * A3 : surveille les mouvements de stock et declenche les evenements metier.
 *
 *   stock passe a 0                    -> OutOfStock  + annonce masquee des recherches
 *   stock passe sous le seuil (>0)     -> StockLow    (alerte vendeur)
 *   stock repasse de 0 a > 0           -> BackInStock (acheteurs abonnes) + annonce reaffichee
 *
 * Les evenements sont publies en Spring ; RabbitEventRelay les envoie a RabbitMQ apres le commit.
 */
@Service
@RequiredArgsConstructor
public class StockAlertService {

    private final AnnonceRepository annonceRepo;
    private final StockAlertRepository alertRepo;
    private final DummyUserDirectory users;
    private final ApplicationEventPublisher events;
    private final ListingsProperties props;

    /**
     * Appele apres un UPDATE atomique du stock (reservation, liberation, ajustement de quantite).
     *
     * @param delta variation du stock disponible : negative a la reservation, positive a la liberation
     */
    @Transactional
    public void afterStockMovement(Long annonceId, int delta) {
        Integer after = annonceRepo.findStock(annonceId);
        if (after == null || delta == 0) {
            return;
        }
        int before = after - delta;
        Annonce a = annonceRepo.findById(annonceId).orElse(null); // sert uniquement au titre et au vendeur
        if (a == null) {
            return;
        }
        // UPDATE en masse : on ne modifie pas l'entite (son stock en memoire peut etre perime)
        if (before > 0 && after == 0) {
            annonceRepo.setVisible(annonceId, false);
        } else if (before <= 0 && after > 0) {
            annonceRepo.setVisible(annonceId, true);
        }
        publishTransitions(annonceId, a.getTitre(), a.getSellerId(), before, after);
    }

    /** Appele quand le vendeur modifie lui-meme le stock (PUT /api/listings/{id}). L'entite est geree : on la modifie directement. */
    @Transactional
    public void afterSellerStockUpdate(Annonce a, int before, int after) {
        a.setVisible(after > 0);
        publishTransitions(a.getId(), a.getTitre(), a.getSellerId(), before, after);
    }

    private void publishTransitions(Long id, String titre, String sellerId, int before, int after) {
        int seuil = props.stock().lowThreshold();
        if (before > 0 && after == 0) {
            events.publishEvent(new OutOfStockEvent(id, titre, sellerId));
        } else if (after > 0 && after <= seuil && before > seuil) {
            events.publishEvent(new StockLowEvent(id, titre, sellerId, after, seuil));
        }
        if (before <= 0 && after > 0) {
            List<String> buyers = alertRepo.findBuyerIdsByAnnonceId(id);
            if (!buyers.isEmpty()) {
                events.publishEvent(new BackInStockEvent(id, titre, after, buyers));
                alertRepo.purgeByAnnonceId(id);
            }
        }
    }

    // ---------- Abonnement d'un acheteur (appele par le controller) ----------

    @Transactional
    public StockAlertResponse subscribe(Long annonceId, String buyerId) {
        UserDto buyer = users.find(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("Acheteur " + buyerId + " introuvable"));
        if (!buyer.isActive()) {
            throw new ForbiddenOperationException("BUYER_NOT_ACTIVE",
                    "Le compte de l'acheteur " + buyerId + " n'est pas actif");
        }
        Annonce a = annonceRepo.findById(annonceId)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce " + annonceId + " introuvable"));
        if (a.getStock() > 0) {
            throw new ConflictException("ALREADY_IN_STOCK",
                    "L'annonce " + annonceId + " est disponible (stock : " + a.getStock() + "), aucune alerte necessaire");
        }
        StockAlert alert = alertRepo.findByAnnonceIdAndBuyerId(annonceId, buyerId).orElseGet(() -> {
            StockAlert s = new StockAlert();
            s.setAnnonceId(annonceId);
            s.setBuyerId(buyerId);
            return alertRepo.save(s);
        });
        return new StockAlertResponse(alert.getId(), alert.getAnnonceId(), alert.getBuyerId());
    }

    @Transactional
    public void unsubscribe(Long annonceId, String buyerId) {
        if (alertRepo.deleteOne(annonceId, buyerId) == 0) {
            throw new ResourceNotFoundException("Alerte introuvable pour l'annonce " + annonceId + " et l'acheteur " + buyerId);
        }
    }
}
