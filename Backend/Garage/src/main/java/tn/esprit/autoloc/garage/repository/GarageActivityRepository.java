package tn.esprit.autoloc.garage.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.garage.domain.GarageActivity;

import java.util.List;
import java.util.UUID;

public interface GarageActivityRepository extends JpaRepository<GarageActivity, UUID> {

    List<GarageActivity> findByGarageIdOrderByOccurredAtDesc(UUID garageId);

    long countByGarageIdAndKind(UUID garageId, GarageActivity.Kind kind);

    java.util.Optional<GarageActivity> findByAppointmentIdAndKind(UUID appointmentId, GarageActivity.Kind kind);
}
