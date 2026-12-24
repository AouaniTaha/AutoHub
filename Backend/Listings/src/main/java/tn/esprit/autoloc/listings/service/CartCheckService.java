package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.listings.client.DummyUserDirectory;
import tn.esprit.autoloc.listings.client.OrderGateway;
import tn.esprit.autoloc.listings.client.VehicleGateway;
import tn.esprit.autoloc.listings.client.dto.OrderSummaryDto;
import tn.esprit.autoloc.listings.client.dto.UserDto;
import tn.esprit.autoloc.listings.client.dto.VehicleDto;
import tn.esprit.autoloc.listings.config.ListingsProperties;
import tn.esprit.autoloc.listings.dto.CartCheckRequest;
import tn.esprit.autoloc.listings.dto.CartCheckResponse;
import tn.esprit.autoloc.listings.dto.CartCheckResponse.LineVerdict;
import tn.esprit.autoloc.listings.dto.CartCheckResponse.Verdict;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.exception.ConflictException;
import tn.esprit.autoloc.listings.exception.ForbiddenOperationException;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.exception.ServiceUnavailableException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;
import tn.esprit.autoloc.listings.repository.CompatibiliteRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * S3 : (Listings -> Vehicle + Order, avec donnees utilisateur factices) verifie un panier avant la commande.
 * Lecture seule : rien n'est reserve, c'est Order qui appellera /reserve ensuite.
 *
 *  - User    (local factice) : l'acheteur existe et son compte est actif
 *  - Vehicle (obligatoire)   : marque / modele / annee pour tester la compatibilite
 *  - Order   (facultatif)    : pieces deja commandees recemment pour ce vehicule ; si Order est
 *                              indisponible, le panier est quand meme verifie avec un avertissement
 *
 * Verdict par ligne : OK, AVERTISSEMENT, INTROUVABLE, INDISPONIBLE, AUTO_ACHAT, INCOMPATIBLE,
 * STOCK_INSUFFISANT, DOUBLON_CATEGORIE. Les lignes identiques sont fusionnees (quantites additionnees).
 */
@Service
@RequiredArgsConstructor
public class CartCheckService {

    private final DummyUserDirectory users;
    private final VehicleGateway vehicles;
    private final OrderGateway orders;
    private final AnnonceRepository annonceRepo;
    private final CompatibiliteRepository compatRepo;
    private final ListingsProperties props;

    public CartCheckResponse check(CartCheckRequest req) {
        UserDto buyer = users.find(req.buyerId())
                .orElseThrow(() -> new ResourceNotFoundException("Acheteur " + req.buyerId() + " introuvable"));
        if (!buyer.isActive()) {
            throw new ForbiddenOperationException("BUYER_NOT_ACTIVE",
                    "Le compte de l'acheteur " + req.buyerId() + " n'est pas actif");
        }
        VehicleDto vehicle = vehicles.find(req.vehicleId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicule " + req.vehicleId() + " introuvable"));
        if (vehicle.marque() == null || vehicle.modele() == null || vehicle.annee() == null) {
            throw new ConflictException("VEHICLE_INCOMPLETE",
                    "Le vehicule " + req.vehicleId() + " n'a pas de marque, modele ou annee renseignes");
        }

        List<String> avertissements = new ArrayList<>();
        if (vehicle.ownerId() != null && !vehicle.ownerId().equals(req.buyerId())) {
            avertissements.add("Ce vehicule n'appartient pas a l'acheteur " + req.buyerId());
        }
        Set<Long> recentlyOrdered = loadRecentlyOrdered(req, avertissements);

        // fusion des lignes identiques
        Map<Long, Integer> quantites = new LinkedHashMap<>();
        for (CartCheckRequest.Item item : req.items()) {
            quantites.merge(item.annonceId(), item.quantite(), Integer::sum);
        }

        Set<String> categoriesVues = new HashSet<>();
        List<LineVerdict> lignes = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : quantites.entrySet()) {
            lignes.add(evaluate(e.getKey(), e.getValue(), req.buyerId(), vehicle, recentlyOrdered, categoriesVues));
        }

        BigDecimal total = BigDecimal.ZERO;
        boolean possible = true;
        for (LineVerdict l : lignes) {
            if (l.verdict().isAchetable()) {
                total = total.add(l.sousTotal());
            } else {
                possible = false;
            }
        }
        String libelle = vehicle.marque() + " " + vehicle.modele() + " " + vehicle.annee();
        return new CartCheckResponse(req.buyerId(), req.vehicleId(), libelle, lignes, total, possible, avertissements);
    }

    private LineVerdict evaluate(Long annonceId, int quantite, String buyerId, VehicleDto vehicle,
                                 Set<Long> recentlyOrdered, Set<String> categoriesVues) {
        Optional<Annonce> found = annonceRepo.findById(annonceId);
        if (found.isEmpty()) {
            return line(annonceId, null, quantite, null, Verdict.INTROUVABLE, "Annonce introuvable");
        }
        Annonce a = found.get();

        if (!a.isVisible()) {
            return line(annonceId, a, quantite, null, Verdict.INDISPONIBLE, "Annonce indisponible (rupture de stock)");
        }
        if (Objects.equals(a.getSellerId(), buyerId)) {
            return line(annonceId, a, quantite, null, Verdict.AUTO_ACHAT, "Un vendeur ne peut pas acheter sa propre annonce");
        }
        if (compatRepo.countCompatible(annonceId, vehicle.marque(), vehicle.modele(), vehicle.annee()) == 0) {
            return line(annonceId, a, quantite, null, Verdict.INCOMPATIBLE,
                    "Cette piece n'est pas declaree compatible avec " + vehicle.marque() + " "
                            + vehicle.modele() + " " + vehicle.annee());
        }
        if (a.getStock() < quantite) {
            return line(annonceId, a, quantite, null, Verdict.STOCK_INSUFFISANT,
                    "Stock insuffisant : " + a.getStock() + " disponible(s) pour " + quantite + " demande(s)");
        }
        String cle = a.getCategorie() == null ? "" : a.getCategorie().trim().toLowerCase(Locale.ROOT);
        if (!cle.isEmpty() && !categoriesVues.add(cle)) {
            return line(annonceId, a, quantite, null, Verdict.DOUBLON_CATEGORIE,
                    "Une autre piece de la categorie \"" + a.getCategorie() + "\" est deja dans le panier");
        }
        if (recentlyOrdered.contains(annonceId)) {
            return line(annonceId, a, quantite, a.getPrix(), Verdict.AVERTISSEMENT,
                    "Cette piece a deja ete commandee pour ce vehicule ces " + props.cart().recentOrderDays() + " derniers jours");
        }
        return line(annonceId, a, quantite, a.getPrix(), Verdict.OK, "OK");
    }

    private LineVerdict line(Long id, Annonce a, int quantite, BigDecimal prix, Verdict v, String message) {
        BigDecimal unit = prix != null ? prix : (a != null ? a.getPrix() : null);
        BigDecimal sub = (prix != null) ? prix.multiply(BigDecimal.valueOf(quantite)) : BigDecimal.ZERO;
        return new LineVerdict(id, a != null ? a.getTitre() : null, quantite, unit, sub, v, message);
    }

    /** Order est facultatif : s'il ne repond pas, on continue sans ce controle. */
    private Set<Long> loadRecentlyOrdered(CartCheckRequest req, List<String> avertissements) {
        try {
            List<OrderSummaryDto> recent = orders.recentOrders(req.buyerId(), req.vehicleId(),
                    props.cart().recentOrderDays());
            return recent.stream()
                    .filter(o -> !"CANCELLED".equalsIgnoreCase(o.status()))
                    .map(OrderSummaryDto::annonceId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        } catch (ServiceUnavailableException e) {
            avertissements.add("Historique de commandes indisponible : la detection des pieces deja commandees est ignoree");
            return Set.of();
        }
    }
}
