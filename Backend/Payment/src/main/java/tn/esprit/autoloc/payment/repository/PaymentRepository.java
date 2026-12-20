package tn.esprit.autoloc.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.payment.entity.Payment;
import tn.esprit.autoloc.payment.entity.PaymentStatus;

import java.util.Optional;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findFirstByOrderIdAndStatus(Long orderId, PaymentStatus status);

    List<Payment> findAllByOrderId(Long orderId);
}
