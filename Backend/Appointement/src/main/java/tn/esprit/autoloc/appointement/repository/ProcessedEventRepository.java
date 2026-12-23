package tn.esprit.autoloc.appointement.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.appointement.model.ProcessedEvent;

import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
