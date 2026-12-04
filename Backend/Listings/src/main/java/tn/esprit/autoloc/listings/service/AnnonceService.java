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

    @Transactional
    public Annonce create(Annonce a) {
        a.setId(null);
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
        a.setTitre(in.getTitre());
        a.setCategorie(in.getCategorie());
        a.setEtat(in.getEtat());
        a.setType(in.getType());
        a.setPrix(in.getPrix());
        a.setStock(in.getStock());
        a.setVille(in.getVille());
        a.getCompatibilites().clear();
        in.getCompatibilites().forEach(c -> { c.setId(null); c.setAnnonce(a); a.getCompatibilites().add(c); });
        return repo.save(a);
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(findById(id));
    }
}
