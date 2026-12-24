package tn.esprit.autoloc.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.order.domain.entity.OrderOutboxEvent;
import tn.esprit.autoloc.order.domain.enums.OutboxStatus;

import java.util.List;
import java.util.UUID;

public interface OrderOutboxEventRepository extends JpaRepository<OrderOutboxEvent, UUID> {
    List<OrderOutboxEvent> findByAggregateIdAndEventType(String aggregateId, String eventType);
    List<OrderOutboxEvent> findByStatusOrderByCreatedAtDesc(OutboxStatus status);
}
