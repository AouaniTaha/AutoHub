package tn.esprit.autoloc.payment.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.autoloc.payment.entity.Payment;
import tn.esprit.autoloc.payment.entity.PaymentMethod;
import tn.esprit.autoloc.payment.entity.PaymentStatus;
import tn.esprit.autoloc.payment.service.PaymentService;
import tn.esprit.autoloc.payment.service.PaymentService.ProcessResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import tn.esprit.autoloc.payment.repository.PaymentRepository;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentRepository payments;

    public PaymentController(PaymentService paymentService, PaymentRepository payments) {
        this.paymentService = paymentService;
        this.payments = payments;
    }

    @GetMapping
    public List<Payment> findAll() {
        return paymentService.findAll();
    }

    @GetMapping("/{id}")
    public Payment findById(@PathVariable Long id) {
        return paymentService.getPayment(id);
    }

    @PostMapping
    public ResponseEntity<Payment> process(@Valid @RequestBody PaymentRequest request) {
        ProcessResult result = paymentService.process(request);
        return response(result.payment(), result.replay());
    }

    @PutMapping("/{id}")
    public Payment updatePending(@PathVariable Long id, @Valid @RequestBody PaymentUpdateRequest request) {
        return paymentService.updatePending(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePending(@PathVariable Long id) {
        paymentService.deletePending(id);
    }

    @PostMapping("/{id}/process")
    public ResponseEntity<Payment> completePending(@PathVariable Long id,
                                                    @RequestBody(required = false) ProcessRequest request) {
        ProcessResult result = paymentService.completePending(id, request != null && request.simulateFailure());
        return response(result.payment(), result.replay());
    }

    private ResponseEntity<Payment> response(Payment payment, boolean replay) {
        if (replay) {
            return ResponseEntity.ok(payment);
        }
        if (payment.getStatus() == PaymentStatus.FAILED) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(payment);
        }
        if (payment.getStatus() == PaymentStatus.PENDING) {
            return ResponseEntity.status(HttpStatus.CREATED).body(payment);
        }
        return ResponseEntity.ok(payment);
    }

    @PostMapping("/{id}/refund")
    @ResponseStatus(HttpStatus.OK)
    public Payment refund(@PathVariable Long id) {
        return paymentService.refund(id);
    }

    /** Internal ORDER contract for the Saga status check. */
    @GetMapping("/orders/{orderId}/status")
    public OrderPaymentStatus orderStatus(@PathVariable Long orderId) {
        List<Payment> orderPayments = payments.findAllByOrderId(orderId);
        Payment latest = orderPayments.stream()
                .max(java.util.Comparator.comparing(Payment::getCreatedAt))
                .orElse(null);
        return new OrderPaymentStatus(orderId, latest == null ? null : latest.getStatus().name(),
                latest == null ? null : latest.getId(), latest == null ? null : latest.getAmount());
    }

    public record OrderPaymentStatus(Long orderId, String status, Long paymentId, BigDecimal amount) { }

    public record PaymentRequest(
            @NotNull Long orderId,
            @NotNull UUID buyerId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
            @NotNull PaymentMethod method,
            @NotBlank @Size(max = 100) String idempotencyKey,
            boolean simulateFailure,
            boolean deferProcessing) {
    }

    public record PaymentUpdateRequest(
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
            @NotNull PaymentMethod method) {
    }

    public record ProcessRequest(boolean simulateFailure) {
    }
}
