package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.listings.client.DummyUserDirectory;
import tn.esprit.autoloc.listings.client.OrderGateway;
import tn.esprit.autoloc.listings.client.dto.SellerOrderStatsDto;
import tn.esprit.autoloc.listings.client.dto.UserDto;
import tn.esprit.autoloc.listings.config.ListingsProperties;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.enums.TypePiece;
import tn.esprit.autoloc.listings.exception.ConflictException;
import tn.esprit.autoloc.listings.exception.ForbiddenOperationException;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.exception.ServiceUnavailableException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;

import java.util.Optional;

/**
 * S1 : (Listings -> Order, avec donnees utilisateur factices) regles de publication d'une annonce.
 *
 *  1. le vendeur doit exister dans le referentiel local, avoir un compte actif et le role vendeur ;
 *  2. une piece OEM (origine constructeur) n'est acceptee que d'un vendeur verifie ;
 *  3. le nombre d'annonces actives est plafonne : non verifie < verifie < pro ;
 *  4. controle synchrone sur Order : un vendeur avec > 30% d'annulations (sur >= 5 commandes) est bloque
 *     (mode degrade : si Order est indisponible, la publication reste autorisee).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SellerPolicyService {

    private static final double MAX_CANCELLATION_RATE = 0.30;
    private static final long MIN_ORDERS_FOR_RATE = 5;

    private final DummyUserDirectory users;
    private final OrderGateway orders;
    private final AnnonceRepository annonceRepo;
    private final ListingsProperties props;

    public void assertCanPublish(Annonce a) {
        UserDto seller = users.find(a.getSellerId())
                .orElseThrow(() -> new ResourceNotFoundException("Vendeur " + a.getSellerId() + " introuvable"));

        if (!seller.isActive()) {
            throw new ForbiddenOperationException("SELLER_NOT_ACTIVE",
                    "Le compte du vendeur " + a.getSellerId() + " n'est pas actif");
        }
        if (!seller.isSeller()) {
            throw new ForbiddenOperationException("NOT_A_SELLER",
                    "L'utilisateur " + a.getSellerId() + " n'a pas le role vendeur");
        }
        if (a.getType() == TypePiece.OEM && !seller.isVerified()) {
            throw new ForbiddenOperationException("OEM_REQUIRES_VERIFIED_SELLER",
                    "Seul un vendeur verifie peut publier une piece OEM");
        }

        try {
            Optional<SellerOrderStatsDto> stats = orders.sellerStats(a.getSellerId());
            if (stats.isPresent()) {
                SellerOrderStatsDto s = stats.get();
                long total = s.totalSales() + s.cancelledOrders();
                if (total >= MIN_ORDERS_FOR_RATE && (double) s.cancelledOrders() / total > MAX_CANCELLATION_RATE) {
                    throw new ForbiddenOperationException("HIGH_CANCELLATION_RATE",
                            "Publication refusee : taux d'annulation trop eleve chez le vendeur " + a.getSellerId());
                }
            }
        } catch (ServiceUnavailableException e) {
            log.warn("Order indisponible lors de la publication pour {} : controle d'annulation ignore (mode degrade)",
                    a.getSellerId());
        }

        var q = props.seller();
        int quota = seller.isPro() ? q.quotaPro() : seller.isVerified() ? q.quotaVerified() : q.quotaUnverified();
        long actives = annonceRepo.countBySellerIdAndVisibleTrue(a.getSellerId());
        if (actives >= quota) {
            throw new ConflictException("QUOTA_EXCEEDED",
                    "Le vendeur " + a.getSellerId() + " a deja " + actives + " annonces actives (maximum : " + quota + ")");
        }
    }
}
