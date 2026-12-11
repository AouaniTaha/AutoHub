package tn.esprit.autoloc.garage.messaging;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {

    List<OutboxMessage> findTop50BySentAtIsNullOrderByCreatedAtAsc();
}
