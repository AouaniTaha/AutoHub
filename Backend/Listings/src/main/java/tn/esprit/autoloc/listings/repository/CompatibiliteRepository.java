package tn.esprit.autoloc.listings.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.autoloc.listings.entity.Compatibilite;

import java.util.List;
import java.util.Optional;

public interface CompatibiliteRepository extends JpaRepository<Compatibilite, Long> {

    List<Compatibilite> findByAnnonceId(Long annonceId);

    Optional<Compatibilite> findByIdAndAnnonceId(Long id, Long annonceId);

    // ---- S3 : 1 annonce precise est-elle compatible avec ce vehicule ? ----
    @Query("""
            SELECT COUNT(c) FROM Compatibilite c
            WHERE c.annonce.id = :annonceId
              AND LOWER(c.marque) = LOWER(:marque)
              AND LOWER(c.modele) = LOWER(:modele)
              AND c.anneeDebut <= :annee
              AND c.anneeFin >= :annee
            """)
    long countCompatible(@Param("annonceId") Long annonceId,
                         @Param("marque") String marque,
                         @Param("modele") String modele,
                         @Param("annee") int annee);
}
