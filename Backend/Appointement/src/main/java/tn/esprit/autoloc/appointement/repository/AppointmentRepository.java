package tn.esprit.autoloc.appointement.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
    List<Appointment> findByCustomerId(UUID customerId);
    List<Appointment> findByGarageId(Long garageId);
    List<Appointment> findByStatus(AppointmentStatus status);
    List<Appointment> findByOrderId(Long orderId);
    List<Appointment> findByStatusAndGarageId(AppointmentStatus status, Long garageId);
    List<Appointment> findByStatusAndServiceNameIgnoreCase(AppointmentStatus status, String serviceName);

    @Query("""
            SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
            FROM Appointment a
            WHERE a.mechanicId = :mechanicId
              AND (:excludeId IS NULL OR a.id <> :excludeId)
              AND a.status <> tn.esprit.autoloc.appointement.model.AppointmentStatus.CANCELLED
              AND a.startAt < :endAt
              AND coalesce(a.endAt, a.startAt) > :startAt
            """)
    boolean existsOverlappingSlot(@Param("mechanicId") Long mechanicId,
                                  @Param("excludeId") UUID excludeId,
                                  @Param("startAt") OffsetDateTime startAt,
                                  @Param("endAt") OffsetDateTime endAt);
}
