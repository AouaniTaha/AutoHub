package tn.esprit.autoloc.listings.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.autoloc.listings.entity.StockAlert;

import java.util.List;
import java.util.Optional;

public interface StockAlertRepository extends JpaRepository<StockAlert, Long> {

    Optional<StockAlert> findByAnnonceIdAndBuyerId(Long annonceId, String buyerId);

    @Query("SELECT s.buyerId FROM StockAlert s WHERE s.annonceId = :annonceId")
    List<String> findBuyerIdsByAnnonceId(@Param("annonceId") Long annonceId);

    /** Les alertes sont a usage unique : supprimees une fois l'evenement BackInStock publie. */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM StockAlert s WHERE s.annonceId = :annonceId")
    int purgeByAnnonceId(@Param("annonceId") Long annonceId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM StockAlert s WHERE s.annonceId = :annonceId AND s.buyerId = :buyerId")
    int deleteOne(@Param("annonceId") Long annonceId, @Param("buyerId") String buyerId);
}
