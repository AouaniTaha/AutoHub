package tn.esprit.autoloc.garage.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.garage.domain.PartsOrder;

import java.util.List;
import java.util.UUID;

public interface PartsOrderRepository extends JpaRepository<PartsOrder, Long> {

    List<PartsOrder> findByGarageIdOrderByCreatedAtDesc(UUID garageId);

    List<PartsOrder> findByListingId(Long listingId);
}
