package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.listings.client.DummyUserDirectory;
import tn.esprit.autoloc.listings.client.OrderGateway;
import tn.esprit.autoloc.listings.client.PaymentGateway;
import tn.esprit.autoloc.listings.client.dto.SellerOrderStatsDto;
import tn.esprit.autoloc.listings.client.dto.SellerPaymentStatsDto;
import tn.esprit.autoloc.listings.client.dto.UserDto;
import tn.esprit.autoloc.listings.dto.TrustReport;
import tn.esprit.autoloc.listings.dto.TrustReport.Badge;
import tn.esprit.autoloc.listings.dto.TrustReport.PrixPosition;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.exception.ServiceUnavailableException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * S4 : (Listings -> Order + Payment, avec donnees utilisateur factices) score de confiance d'une annonce, de 0 a 100.
 *
 * Base 50, puis :
 *   profil (local)     : verifie +15 ; anciennete >= 12 mois +10, >= 3 mois +5 ; vendeur introuvable -20 ;
 *                        compte non actif : score plafonne a 20
 *   historique (Order) : ventes >= 50 +15, >= 10 +10, >= 1 +5 ;
 *                        taux d'annulation > 20% -20, > 10% -10, <= 5% avec >= 10 ventes +5
 *   paiements (Payment): compte de versement verifie +5 ;
 *                        taux de litiges/remboursements > 15% -15, > 5% -5, 0% avec >= 10 paiements +5
 *   prix (Listings)    : compare a la mediane des annonces comparables (meme categorie, meme etat, >= 3) :
 *                        plus de 50% sous le marche -15 (prix suspect), plus de 50% au-dessus -5, +/-15% +5
 *
 * Badge : >= 75 FIABLE, >= 50 STANDARD, sinon A_SURVEILLER.
 * Si Order ou Payment ne repond pas, le score est calcule avec ce qu'on a et "degrade" passe a true.
 */
@Service
@RequiredArgsConstructor
public class TrustScoreService {

    private final AnnonceRepository annonceRepo;
    private final DummyUserDirectory users;
    private final OrderGateway orders;
    private final PaymentGateway payments;

    public TrustReport evaluate(Long annonceId) {
        Annonce a = annonceRepo.findById(annonceId)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce " + annonceId + " introuvable"));

        List<String> sourcesIndisponibles = new ArrayList<>();
        List<String> raisons = new ArrayList<>();
        int score = 50;
        Integer plafond = null;

        // ---------- profil vendeur (donnees factices locales) ----------
        Optional<UserDto> seller = users.find(a.getSellerId());
        if (seller.isEmpty()) {
            score -= 20;
            raisons.add("Profil vendeur introuvable (-20)");
        } else {
            UserDto u = seller.get();
            if (u.isVerified()) {
                score += 15;
                raisons.add("Vendeur verifie (+15)");
            }
            if (u.memberSince() != null) {
                long mois = ChronoUnit.MONTHS.between(u.memberSince(), LocalDateTime.now());
                if (mois >= 12) {
                    score += 10;
                    raisons.add("Membre depuis plus d'un an (+10)");
                } else if (mois >= 3) {
                    score += 5;
                    raisons.add("Membre depuis plus de 3 mois (+5)");
                }
            }
            if (!u.isActive()) {
                plafond = 20;
                raisons.add("Compte vendeur non actif (score plafonne a 20)");
            }
        }

        // ---------- historique de ventes (Order) ----------
        Optional<SellerOrderStatsDto> stats = Optional.empty();
        try {
            stats = orders.sellerStats(a.getSellerId());
        } catch (ServiceUnavailableException e) {
            sourcesIndisponibles.add("order");
        }
        if (stats.isPresent()) {
            SellerOrderStatsDto s = stats.get();
            if (s.totalSales() >= 50) {
                score += 15;
                raisons.add("Plus de 50 ventes (+15)");
            } else if (s.totalSales() >= 10) {
                score += 10;
                raisons.add("Plus de 10 ventes (+10)");
            } else if (s.totalSales() >= 1) {
                score += 5;
                raisons.add("Au moins une vente (+5)");
            }
            long total = s.totalSales() + s.cancelledOrders();
            if (total > 0) {
                double taux = (double) s.cancelledOrders() / total;
                if (taux > 0.20) {
                    score -= 20;
                    raisons.add("Taux d'annulation superieur a 20% (-20)");
                } else if (taux > 0.10) {
                    score -= 10;
                    raisons.add("Taux d'annulation superieur a 10% (-10)");
                } else if (taux <= 0.05 && s.totalSales() >= 10) {
                    score += 5;
                    raisons.add("Taux d'annulation tres faible (+5)");
                }
            }
        }

        // ---------- fiabilite paiements (Payment) ----------
        Optional<SellerPaymentStatsDto> payStats = Optional.empty();
        try {
            payStats = payments.sellerStats(a.getSellerId());
        } catch (ServiceUnavailableException e) {
            sourcesIndisponibles.add("payment");
        }
        if (payStats.isPresent()) {
            SellerPaymentStatsDto p = payStats.get();
            if (p.payoutVerified()) {
                score += 5;
                raisons.add("Compte de versement verifie (+5)");
            }
            long totalPay = p.completedPayments() + p.disputedPayments();
            if (totalPay > 0) {
                double tauxLitige = (double) p.disputedPayments() / totalPay;
                if (tauxLitige > 0.15) {
                    score -= 15;
                    raisons.add("Taux de litiges paiement superieur a 15% (-15)");
                } else if (tauxLitige > 0.05) {
                    score -= 5;
                    raisons.add("Taux de litiges paiement superieur a 5% (-5)");
                } else if (p.disputedPayments() == 0 && p.completedPayments() >= 10) {
                    score += 5;
                    raisons.add("Aucun litige paiement sur 10+ transactions (+5)");
                }
            }
        }

        // ---------- prix par rapport au marche (donnees locales) ----------
        BigDecimal mediane = median(annonceRepo.findComparablePrices(a.getCategorie(), a.getEtat(), a.getId()));
        PrixPosition position = null;
        if (mediane != null) {
            double ecart = a.getPrix().subtract(mediane).divide(mediane, 4, RoundingMode.HALF_UP).doubleValue();
            if (ecart < -0.50) {
                score -= 15;
                position = PrixPosition.SOUS_LE_MARCHE;
                raisons.add("Prix plus de 50% sous la mediane du marche : prix suspect (-15)");
            } else if (ecart > 0.50) {
                score -= 5;
                position = PrixPosition.AU_DESSUS;
                raisons.add("Prix plus de 50% au-dessus de la mediane du marche (-5)");
            } else if (Math.abs(ecart) <= 0.15) {
                score += 5;
                position = PrixPosition.DANS_LA_MOYENNE;
                raisons.add("Prix coherent avec le marche (+5)");
            } else {
                position = ecart < 0 ? PrixPosition.SOUS_LE_MARCHE : PrixPosition.AU_DESSUS;
            }
        }

        if (plafond != null) {
            score = Math.min(score, plafond);
        }
        score = Math.max(0, Math.min(100, score));
        Badge badge = score >= 75 ? Badge.FIABLE : score >= 50 ? Badge.STANDARD : Badge.A_SURVEILLER;

        return new TrustReport(a.getId(), a.getSellerId(), score, badge, mediane, position, raisons,
                !sourcesIndisponibles.isEmpty(), sourcesIndisponibles);
    }

    /** Mediane des prix, ou null s'il y a moins de 3 annonces comparables. */
    private BigDecimal median(List<BigDecimal> prices) {
        if (prices == null || prices.size() < 3) {
            return null;
        }
        List<BigDecimal> sorted = new ArrayList<>(prices);
        Collections.sort(sorted);
        int n = sorted.size();
        if (n % 2 == 1) {
            return sorted.get(n / 2);
        }
        return sorted.get(n / 2 - 1).add(sorted.get(n / 2)).divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
    }
}
