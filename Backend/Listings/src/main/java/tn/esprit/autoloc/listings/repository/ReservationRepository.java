package tn.esprit.autoloc.listings.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.autoloc.listings.entity.Reservation;
import tn.esprit.autoloc.listings.enums.StatutReservation;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    Optional<Reservation> findByOrderId(String orderId);

    List<Reservation> findByOrderIdIn(Collection<String> orderIds);

    // Verrou en ecriture : deux changements de statut simultanes sur la meme reservation sont serialises
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r WHERE r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT r FROM Reservation r
            WHERE (:orderId IS NULL OR r.orderId = :orderId)
              AND (:annonceId IS NULL OR r.annonce.id = :annonceId)
              AND (:statut IS NULL OR r.statut = :statut)
            """)
    Page<Reservation> search(@Param("orderId") String orderId,
                             @Param("annonceId") Long annonceId,
                             @Param("statut") StatutReservation statut,
                             Pageable pageable);

    // A2 : reservations RESERVED plus anciennes que la limite (les lignes sans createdAt sont ignorees)
    @Query("""
            SELECT r.id FROM Reservation r
            WHERE r.statut = :statut AND r.createdAt < :limit
            ORDER BY r.createdAt
            """)
    List<Long> findIdsByStatutCreatedBefore(@Param("statut") StatutReservation statut,
                                            @Param("limit") Instant limit,
                                            Pageable pageable);
}
