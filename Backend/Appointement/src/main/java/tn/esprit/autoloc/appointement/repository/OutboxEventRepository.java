package tn.esprit.autoloc.appointement.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.appointement.model.OutboxEvent;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findBySentAtIsNull();
}
