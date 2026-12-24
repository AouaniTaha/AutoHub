package tn.esprit.autoloc.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.payment.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}
