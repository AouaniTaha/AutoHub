package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.entity.Compatibilite;
import tn.esprit.autoloc.listings.exception.ResourceNotFoundException;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;
import tn.esprit.autoloc.listings.repository.CompatibiliteRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CompatibiliteService {

    private final CompatibiliteRepository repo;
    private final AnnonceRepository annonceRepo;

    @Transactional(readOnly = true)
    public List<Compatibilite> findAll(Long annonceId) {
        requireAnnonce(annonceId);
        return repo.findByAnnonceId(annonceId);
    }

    @Transactional(readOnly = true)
    public Compatibilite findOne(Long annonceId, Long id) {
        return repo.findByIdAndAnnonceId(id, annonceId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Compatibilite " + id + " introuvable pour l'annonce " + annonceId));
    }

    @Transactional
    public Compatibilite create(Long annonceId, Compatibilite in) {
        Annonce a = requireAnnonce(annonceId);
        in.setId(null);
        in.setAnnonce(a);
        Compatibilite saved = repo.save(in);
        a.getCompatibilites().add(saved);
        return saved;
    }

    @Transactional
    public Compatibilite update(Long annonceId, Long id, Compatibilite in) {
        Compatibilite c = findOne(annonceId, id);
        c.setMarque(in.getMarque());
        c.setModele(in.getModele());
        c.setAnneeDebut(in.getAnneeDebut());
        c.setAnneeFin(in.getAnneeFin());
        return c;
    }

    @Transactional
    public void delete(Long annonceId, Long id) {
        Compatibilite c = findOne(annonceId, id);
        // orphanRemoval = true sur Annonce.compatibilites : le retrait de la liste supprime la ligne
        requireAnnonce(annonceId).getCompatibilites().remove(c);
    }

    @Transactional(readOnly = true)
    public Page<Annonce> findCompatibleAnnonces(String marque, String modele, int annee, Pageable pageable) {
        return annonceRepo.findCompatibleAnnonces(marque, modele, annee, pageable);
    }

    private Annonce requireAnnonce(Long annonceId) {
        return annonceRepo.findById(annonceId)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce " + annonceId + " introuvable"));
    }
}
