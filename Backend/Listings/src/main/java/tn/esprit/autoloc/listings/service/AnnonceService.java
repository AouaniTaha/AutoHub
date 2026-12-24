package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.enums.Etat;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class AnnonceService {

    private final AnnonceRepository repo;
    private final SellerPolicyService sellerPolicy;
    private final StockAlertService stockAlerts;

    // Pas de @Transactional : l'appel a User (S1) ne doit pas garder une connexion BD ouverte.
    // repo.save() ouvre sa propre transaction (cascade des compatibilites incluse).
    public Annonce create(Annonce a) {
        sellerPolicy.assertCanPublish(a);                        // S1 : appel synchrone vers User
        a.setId(null);
        a.setStockReserve(0);                                    // jamais fourni par le client
        a.setVisible(a.getStock() > 0);                          // pas de stock = pas visible
        a.getCompatibilites().forEach(c -> { c.setId(null); c.setAnnonce(a); });
        return repo.save(a);
    }

    @Transactional(readOnly = true)
    public Page<Annonce> search(String categorie, Etat etat, BigDecimal prixMax, String ville, Pageable pageable) {
        return repo.search(categorie, etat, prixMax, ville, pageable);
    }

    @Transactional(readOnly = true)
    public Annonce findById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce " + id + " introuvable"));
    }

    @Transactional
    public Annonce update(Long id, Annonce in) {
        Annonce a = findById(id);
        int stockBefore = a.getStock();
        a.setTitre(in.getTitre());
        a.setCategorie(in.getCategorie());
        a.setEtat(in.getEtat());
        a.setType(in.getType());
        a.setPrix(in.getPrix());
        a.setStock(in.getStock());
        a.setVille(in.getVille());
        a.getCompatibilites().clear();
        in.getCompatibilites().forEach(c -> { c.setId(null); c.setAnnonce(a); a.getCompatibilites().add(c); });
        stockAlerts.afterSellerStockUpdate(a, stockBefore, a.getStock());   // A3 : visibilite + alertes
        return repo.save(a);
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(findById(id));
    }
}
