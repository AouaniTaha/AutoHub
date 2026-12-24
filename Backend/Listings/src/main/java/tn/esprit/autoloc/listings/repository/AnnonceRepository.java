package tn.esprit.autoloc.listings.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.enums.Etat;

import java.math.BigDecimal;
import java.util.List;

public interface AnnonceRepository extends JpaRepository<Annonce, Long> {

    @Query("""
            SELECT a FROM Annonce a
            WHERE a.visible = true
              AND (:categorie IS NULL OR a.categorie = :categorie)
              AND (:etat IS NULL OR a.etat = :etat)
              AND (:prixMax IS NULL OR a.prix <= :prixMax)
              AND (:ville IS NULL OR LOWER(a.ville) = LOWER(CAST(:ville AS string)))
            """)
    Page<Annonce> search(@Param("categorie") String categorie,
                         @Param("etat") Etat etat,
                         @Param("prixMax") BigDecimal prixMax,
                         @Param("ville") String ville,
                         Pageable pageable);

    // ---- Operations atomiques sur le stock (RG2 : jamais de stock negatif) ----
    // Chaque requete est un UPDATE conditionnel unique : le retour est le nombre
    // de lignes modifiees (0 = condition non remplie).

    /** stock = stock - q ; stockReserve = stockReserve + q, si stock >= q. */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Annonce a
            SET a.stock = a.stock - :q, a.stockReserve = a.stockReserve + :q
            WHERE a.id = :id AND a.stock >= :q
            """)
    int reserveStock(@Param("id") Long id, @Param("q") int q);

    /** Vente definitive : stockReserve = stockReserve - q. */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Annonce a
            SET a.stockReserve = a.stockReserve - :q
            WHERE a.id = :id AND a.stockReserve >= :q
            """)
    int confirmStock(@Param("id") Long id, @Param("q") int q);

    /** Liberation d'une reservation en cours : stock + q, stockReserve - q. */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Annonce a
            SET a.stock = a.stock + :q, a.stockReserve = a.stockReserve - :q
            WHERE a.id = :id AND a.stockReserve >= :q
            """)
    int releaseStock(@Param("id") Long id, @Param("q") int q);

    /** Annulation apres vente definitive (CONFIRMED -> RELEASED) : stock + q. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Annonce a SET a.stock = a.stock + :q WHERE a.id = :id")
    int restock(@Param("id") Long id, @Param("q") int q);

    // ---- S1 / S4 / A3 ----

    /** S1 : nombre d'annonces actives (visibles) d'un vendeur, pour appliquer son quota. */
    long countBySellerIdAndVisibleTrue(String sellerId);

    /** S4 : prix des annonces comparables (meme categorie, meme etat) pour situer le prix par rapport au marche. */
    @Query("""
            SELECT a.prix FROM Annonce a
            WHERE a.visible = true AND a.categorie = :categorie AND a.etat = :etat AND a.id <> :id
            """)
    List<BigDecimal> findComparablePrices(@Param("categorie") String categorie,
                                          @Param("etat") Etat etat,
                                          @Param("id") Long id);

    /** A3 : stock courant lu en base (une requete scalaire ignore le cache de la session apres un UPDATE en masse). */
    @Query("SELECT a.stock FROM Annonce a WHERE a.id = :id")
    Integer findStock(@Param("id") Long id);

    /** A3 : masque / reaffiche une annonce sans toucher aux autres colonnes. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Annonce a SET a.visible = :visible WHERE a.id = :id")
    int setVisible(@Param("id") Long id, @Param("visible") boolean visible);

    // Annonces compatibles avec un vehicule (utilise par Vehicle via Feign)
    @Query("""
            SELECT a FROM Annonce a
            WHERE a.visible = true AND EXISTS (
                SELECT 1 FROM Compatibilite c
                WHERE c.annonce = a
                  AND LOWER(c.marque) = LOWER(:marque)
                  AND LOWER(c.modele) = LOWER(:modele)
                  AND c.anneeDebut <= :annee
                  AND c.anneeFin >= :annee
            )
            """)
    Page<Annonce> findCompatibleAnnonces(@Param("marque") String marque,
                                         @Param("modele") String modele,
                                         @Param("annee") int annee,
                                         Pageable pageable);

    // ---- S2 : toutes les annonces compatibles et disponibles (le classement se fait en Java) ----
    @Query("""
            SELECT a FROM Annonce a
            WHERE a.visible = true AND a.stock > 0 AND EXISTS (
                SELECT 1 FROM Compatibilite c
                WHERE c.annonce = a
                  AND LOWER(c.marque) = LOWER(:marque)
                  AND LOWER(c.modele) = LOWER(:modele)
                  AND c.anneeDebut <= :annee
                  AND c.anneeFin >= :annee
            )
            """)
    List<Annonce> findAllCompatibleAvailable(@Param("marque") String marque,
                                             @Param("modele") String modele,
                                             @Param("annee") int annee);
}
