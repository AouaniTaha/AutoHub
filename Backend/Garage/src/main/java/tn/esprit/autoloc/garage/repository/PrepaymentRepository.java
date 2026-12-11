package tn.esprit.autoloc.garage.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.garage.domain.Prepayment;

import java.util.Optional;
import java.util.UUID;

public interface PrepaymentRepository extends JpaRepository<Prepayment, Long> {

    Optional<Prepayment> findByGarageIdAndServiceIdAndVehicleId(UUID garageId, UUID serviceId, Long vehicleId);
}
