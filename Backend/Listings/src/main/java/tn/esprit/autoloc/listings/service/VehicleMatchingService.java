package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.listings.client.VehicleGateway;
import tn.esprit.autoloc.listings.client.dto.VehicleDto;
import tn.esprit.autoloc.listings.dto.VehiclePartMatch;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.enums.Etat;
import tn.esprit.autoloc.listings.enums.TypePiece;
import tn.esprit.autoloc.listings.exception.ConflictException;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * S2 : (Listings -> Vehicle) pieces compatibles avec UN vehicule, classees par pertinence.
 *
 * Le vehicule (marque, modele, annee) est lu dans Vehicle, puis on cherche les annonces disponibles
 * dont une compatibilite couvre ce vehicule. Classement (score decroissant, puis prix croissant) :
 *   type   : OEM +30, AFTERMARKET +10
 *   etat   : NEUF +30, OCCASION +15, CASSE 0
 *   stock  : >= 5 pieces +5
 *   ville  : meme ville que l'acheteur +10 (si fournie)
 */
@Service
@RequiredArgsConstructor
public class VehicleMatchingService {

    private final VehicleGateway vehicles;
    private final AnnonceRepository annonceRepo;

    public Page<VehiclePartMatch> findForVehicle(String vehicleId, String categorie, String ville, Pageable pageable) {
        VehicleDto v = vehicles.find(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicule " + vehicleId + " introuvable"));
        if (v.marque() == null || v.modele() == null || v.annee() == null) {
            throw new ConflictException("VEHICLE_INCOMPLETE",
                    "Le vehicule " + vehicleId + " n'a pas de marque, modele ou annee renseignes");
        }

        List<VehiclePartMatch> ranked = annonceRepo.findAllCompatibleAvailable(v.marque(), v.modele(), v.annee())
                .stream()
                .filter(a -> categorie == null || categorie.equalsIgnoreCase(a.getCategorie()))
                .map(a -> score(a, ville))
                .sorted(Comparator.<VehiclePartMatch>comparingInt(VehiclePartMatch::score).reversed()
                        .thenComparing(m -> m.annonce().getPrix()))
                .toList();

        // pagination en memoire (le classement n'est pas exprimable en SQL) : acceptable pour quelques centaines de pieces
        int from = (int) Math.min(pageable.getOffset(), ranked.size());
        int to = Math.min(from + pageable.getPageSize(), ranked.size());
        return new PageImpl<>(ranked.subList(from, to), pageable, ranked.size());
    }

    private VehiclePartMatch score(Annonce a, String ville) {
        int score = 0;
        List<String> raisons = new ArrayList<>();

        if (a.getType() == TypePiece.OEM) {
            score += 30;
            raisons.add("Piece d'origine constructeur (OEM)");
        } else {
            score += 10;
            raisons.add("Piece aftermarket");
        }
        if (a.getEtat() == Etat.NEUF) {
            score += 30;
            raisons.add("Neuve");
        } else if (a.getEtat() == Etat.OCCASION) {
            score += 15;
            raisons.add("Occasion");
        } else {
            raisons.add("Etat : casse (pour pieces)");
        }
        if (a.getStock() >= 5) {
            score += 5;
            raisons.add("Bonne disponibilite (" + a.getStock() + " en stock)");
        }
        if (ville != null && ville.equalsIgnoreCase(a.getVille())) {
            score += 10;
            raisons.add("Dans votre ville (" + a.getVille() + ")");
        }
        return new VehiclePartMatch(a, score, raisons);
    }
}
