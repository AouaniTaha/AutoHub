package tn.esprit.autoloc.payment.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.payment.controller.PaymentController.PaymentRequest;
import tn.esprit.autoloc.payment.controller.PaymentController.PaymentUpdateRequest;
import tn.esprit.autoloc.payment.entity.Payment;
import tn.esprit.autoloc.payment.entity.PaymentStatus;
import tn.esprit.autoloc.payment.repository.PaymentRepository;

import java.util.List;

@Service
public class PaymentService {

    private final PaymentRepository payments;

    public PaymentService(PaymentRepository payments) {
        this.payments = payments;
    }

    @Transactional
    public ProcessResult process(PaymentRequest request) {
        Payment existing = payments.findByIdempotencyKey(request.idempotencyKey()).orElse(null);
        if (existing != null) {
            if (!sameRequest(existing, request)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cette clé d'idempotence a déjà été utilisée avec des données différentes");
            }
            return new ProcessResult(existing, true);
        }

        if (payments.findFirstByOrderIdAndStatus(request.orderId(), PaymentStatus.SUCCESS).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette commande possède déjà un paiement réussi");
        }

        Payment payment = new Payment();
        payment.setOrderId(request.orderId());
        payment.setBuyerId(request.buyerId());
        payment.setAmount(request.amount());
        payment.setCurrency(request.currency());
        payment.setMethod(request.method());
        payment.setIdempotencyKey(request.idempotencyKey());

        if (request.deferProcessing()) {
            payment.setStatus(PaymentStatus.PENDING);
        } else {
            complete(payment, request.simulateFailure());
        }

        try {
            return new ProcessResult(payments.saveAndFlush(payment), false);
        } catch (DataIntegrityViolationException exception) {
            // A concurrent request may have won the unique idempotency/order index race.
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un paiement pour cette clé ou cette commande a été enregistré simultanément");
        }
    }

    @Transactional
    public Payment updatePending(Long id, PaymentUpdateRequest request) {
        Payment payment = getPayment(id);
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seul un paiement PENDING peut être modifié");
        }
        payment.setAmount(request.amount());
        payment.setCurrency(request.currency());
        payment.setMethod(request.method());
        return payments.save(payment);
    }

    @Transactional
    public void deletePending(Long id) {
        Payment payment = getPayment(id);
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seul un paiement PENDING peut être supprimé avant son traitement");
        }
        payments.delete(payment);
    }

    @Transactional
    public ProcessResult completePending(Long id, boolean simulateFailure) {
        Payment payment = getPayment(id);
        if (payment.getStatus() != PaymentStatus.PENDING) {
            return new ProcessResult(payment, true); // Repeated processing is idempotent.
        }
        if (!simulateFailure
                && payments.findFirstByOrderIdAndStatus(payment.getOrderId(), PaymentStatus.SUCCESS).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette commande possède déjà un paiement réussi");
        }
        complete(payment, simulateFailure);
        return new ProcessResult(payments.save(payment), false);
    }

    @Transactional
    public Payment refund(Long id) {
        Payment payment = getPayment(id);
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return payment;
        }
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seul un paiement SUCCESS peut être remboursé");
        }
        payment.setStatus(PaymentStatus.REFUNDED);
        return payments.save(payment);
    }

    @Transactional(readOnly = true)
    public List<Payment> findAll() {
        return payments.findAll();
    }

    @Transactional(readOnly = true)
    public Payment getPayment(Long id) {
        return payments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paiement introuvable"));
    }

    private boolean sameRequest(Payment payment, PaymentRequest request) {
        boolean sameOutcome = payment.getStatus() == PaymentStatus.PENDING
                ? request.deferProcessing()
                : !request.deferProcessing()
                    && (payment.getFailureReason() == null) == !request.simulateFailure();
        return sameOutcome
                && payment.getOrderId().equals(request.orderId())
                && payment.getBuyerId().equals(request.buyerId())
                && payment.getAmount().compareTo(request.amount()) == 0
                && payment.getCurrency().equals(request.currency())
                && payment.getMethod() == request.method();
    }

    private void complete(Payment payment, boolean simulateFailure) {
        if (simulateFailure) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Échec simulé du paiement");
        } else {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setFailureReason(null);
        }
    }

    public record ProcessResult(Payment payment, boolean replay) {
    }
}
