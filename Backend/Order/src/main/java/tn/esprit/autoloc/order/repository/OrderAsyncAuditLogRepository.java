package tn.esprit.autoloc.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.order.domain.entity.OrderAsyncAuditLog;

import java.util.List;

public interface OrderAsyncAuditLogRepository extends JpaRepository<OrderAsyncAuditLog, Long> {
    List<OrderAsyncAuditLog> findByEventTypeOrderByReceivedAtDesc(String eventType);
    List<OrderAsyncAuditLog> findAllByOrderByReceivedAtDesc();
}
