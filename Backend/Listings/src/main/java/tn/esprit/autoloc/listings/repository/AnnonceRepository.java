package tn.esprit.autoloc.listings.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.enums.Etat;

import java.math.BigDecimal;

public interface AnnonceRepository extends JpaRepository<Annonce, Long> {

    @Query("""
            SELECT a FROM Annonce a
            WHERE (:categorie IS NULL OR a.categorie = :categorie)
              AND (:etat IS NULL OR a.etat = :etat)
              AND (:prixMax IS NULL OR a.prix <= :prixMax)
              AND (:ville IS NULL OR LOWER(a.ville) = LOWER(CAST(:ville AS string)))
            """)
    Page<Annonce> search(@Param("categorie") String categorie,
                         @Param("etat") Etat etat,
                         @Param("prixMax") BigDecimal prixMax,
                         @Param("ville") String ville,
                         Pageable pageable);
}
