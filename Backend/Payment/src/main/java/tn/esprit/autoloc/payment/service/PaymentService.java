package tn.esprit.autoloc.payment.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.payment.controller.PaymentController.PaymentRequest;
import tn.esprit.autoloc.payment.controller.PaymentController.PaymentUpdateRequest;
import tn.esprit.autoloc.payment.entity.Payment;
import tn.esprit.autoloc.payment.entity.PaymentStatus;
import tn.esprit.autoloc.payment.repository.PaymentRepository;
import tn.esprit.autoloc.payment.repository.ProcessedEventRepository;
import tn.esprit.autoloc.payment.entity.ProcessedEvent;
import tn.esprit.autoloc.payment.client.OrderClient;
import tn.esprit.autoloc.payment.client.ListingsClient;
import tn.esprit.autoloc.payment.client.OrderClient.OrderDetails;
import tn.esprit.autoloc.payment.client.OrderClient.OrderItem;
import tn.esprit.autoloc.payment.client.ListingsClient.ListingDetails;
import tn.esprit.autoloc.payment.client.ListingsClient.ReservationDetails;
import tn.esprit.autoloc.payment.client.ListingsClient.ReservationPage;
import tn.esprit.autoloc.payment.config.RabbitConfiguration;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import feign.FeignException;

import java.util.List;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final OrderClient orders;
    private final ListingsClient listings;
    private final ProcessedEventRepository processedEvents;
    private final RabbitTemplate rabbit;

    public PaymentService(PaymentRepository payments, OrderClient orders, ListingsClient listings,
                          ProcessedEventRepository processedEvents, RabbitTemplate rabbit) {
        this.payments = payments;
        this.orders = orders;
        this.listings = listings;
        this.processedEvents = processedEvents;
        this.rabbit = rabbit;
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

        OrderDetails order = getOrder(request.orderId());
        validateOrder(order, request.orderId(), request.buyerId(), request.amount());
        validateReservations(order);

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
            Payment saved = payments.saveAndFlush(payment);
            synchronizeSuccessfulPaymentWithOrder(saved);
            publishAfterCommit(() -> publishPaymentEvent(saved));
            return new ProcessResult(saved, false);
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
        Payment saved = payments.save(payment);
        synchronizeSuccessfulPaymentWithOrder(saved);
        publishAfterCommit(() -> publishPaymentEvent(saved));
        return new ProcessResult(saved, false);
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
        OrderDetails order = getOrder(payment.getOrderId());
        if (!"CANCELLED".equalsIgnoreCase(order.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La commande doit être annulée avant le remboursement");
        }
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setRefundedAmount(payment.getAmount());
        payment.setRefundedAt(Instant.now());
        return payments.save(payment);
    }

    @Transactional
    public void handleOrderCancelled(OrderCancelledEvent event) {
        if (event == null || event.eventId() == null || event.eventId().isBlank() || event.orderId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Événement OrderCancelled invalide");
        }
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        OrderDetails order = getOrder(event.orderId());
        if (!"CANCELLED".equalsIgnoreCase(order.status())) {
            processedEvents.save(new ProcessedEvent(event.eventId()));
            publishAfterCommit(() -> publishRefundEvent(event, null, "RefundNotEligible", "Commande non éligible au remboursement"));
            return;
        }
        Payment payment = payments.findFirstByOrderIdAndStatus(event.orderId(), PaymentStatus.SUCCESS).orElse(null);
        if (payment == null) {
            processedEvents.save(new ProcessedEvent(event.eventId()));
            publishAfterCommit(() -> publishRefundEvent(event, null, "RefundNotRequired", "Aucun paiement réussi à rembourser"));
            return;
        }
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setRefundedAmount(payment.getAmount());
        payment.setRefundedAt(Instant.now());
        payments.save(payment);
        processedEvents.save(new ProcessedEvent(event.eventId()));
        publishAfterCommit(() -> publishRefundEvent(event, payment, "RefundCompleted", null));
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

    private OrderDetails getOrder(Long orderId) {
        try {
            OrderDetails order = orders.getOrder(orderId);
            if (order == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "ORDER a renvoyé une réponse vide");
            }
            return order;
        } catch (FeignException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande introuvable", ex);
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service ORDER est indisponible ou son contrat REST est incomplet", ex);
        }
    }

    private void synchronizeSuccessfulPaymentWithOrder(Payment payment) {
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            return;
        }
        try {
            OrderDetails updated = orders.updateOrderStatus(payment.getOrderId(),
                    new OrderClient.UpdateOrderStatusRequest("PAID"));
            if (updated == null || updated.id() == null
                    || !payment.getOrderId().equals(updated.id())
                    || !"PAID".equalsIgnoreCase(updated.status())) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "ORDER n'a pas confirmé le passage de la commande à PAID");
            }
        } catch (FeignException ex) {
            if (ex.status() == HttpStatus.NOT_FOUND.value()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Commande introuvable lors de sa mise à jour dans ORDER", ex);
            }
            if (ex.status() == HttpStatus.CONFLICT.value()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "ORDER a refusé le passage de la commande à PAID", ex);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Impossible de mettre à jour le statut de la commande dans ORDER", ex);
        }
    }

    private void validateReservations(OrderDetails order) {
        if (order.items() == null || order.items().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La commande ne contient aucun article à payer");
        }
        List<ReservationDetails> orderReservations = getReservations(order.id());
        for (OrderItem item : order.items()) {
            if (item.reservationId() == null || item.listingId() == null
                    || item.quantity() == null || item.quantity() < 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Un article de la commande ne possède pas de réservation valide");
            }
            try {
                ReservationDetails reservation = orderReservations.stream()
                        .filter(r -> "RESERVED".equalsIgnoreCase(r.statut()))
                        .filter(r -> String.valueOf(order.id()).equals(r.orderId()))
                        .filter(r -> item.listingId().equals(r.annonceId()))
                        .filter(r -> item.quantity().equals(r.quantite()))
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                                "Aucune réservation RESERVED correspondante pour cet article"));
                orderReservations.remove(reservation);
                ListingDetails listing = listings.getListing(item.listingId());
                if (listing == null || !item.listingId().equals(listing.id())
                        || !Boolean.TRUE.equals(listing.visible())
                        || listing.stockReserve() == null || listing.stockReserve() < item.quantity()) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "L'annonce est indisponible ou le stock réservé est insuffisant");
                }
            } catch (FeignException.NotFound ex) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Annonce ou réservation introuvable dans LISTINGS", ex);
            } catch (FeignException ex) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Le service LISTINGS est indisponible", ex);
            }
        }
    }

    private List<ReservationDetails> getReservations(Long orderId) {
        try {
            List<ReservationDetails> reservations = new java.util.ArrayList<>();
            int page = 0;
            int totalPages;
            do {
                ReservationPage response = listings.searchReservations(String.valueOf(orderId), page, 100);
                if (response == null || response.content() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                            "LISTINGS a renvoyé une réponse de réservations invalide");
                }
                reservations.addAll(response.content());
                totalPages = response.totalPages();
                page++;
            } while (page < totalPages);
            return reservations;
        } catch (FeignException ex) {
            if (ex.status() >= 400 && ex.status() < 500) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "LISTINGS a refusé la recherche des réservations pour cette commande", ex);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Impossible de joindre LISTINGS pour vérifier les réservations", ex);
        }
    }

    private void validateOrder(OrderDetails order, Long orderId, UUID buyerId, BigDecimal amount) {
        if (order.id() == null || !orderId.equals(order.id())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "ORDER a renvoyé une commande invalide");
        }
        if (!"PENDING".equalsIgnoreCase(order.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La commande doit être PENDING avant le paiement");
        }
        if (!buyerId.equals(order.buyerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "L'acheteur ne correspond pas à la commande");
        }
        if (order.totalAmount() == null || order.totalAmount().compareTo(amount) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le montant ne correspond pas au montant officiel de la commande");
        }
    }

    private void publishPaymentEvent(Payment payment) {
        String eventType = payment.getStatus() == PaymentStatus.SUCCESS ? "PaymentSucceeded"
                : payment.getStatus() == PaymentStatus.FAILED ? "PaymentFailed" : "PaymentPending";
        rabbit.convertAndSend(RabbitConfiguration.PAYMENT_EXCHANGE, eventType,
                new PaymentEvent(UUID.randomUUID().toString(), eventType, payment.getId(), payment.getOrderId(),
                        payment.getBuyerId(), payment.getAmount(), payment.getCurrency(),
                        payment.getStatus().name(), payment.getCreatedAt()));
    }

    private void publishRefundEvent(OrderCancelledEvent source, Payment payment, String eventType, String reason) {
        rabbit.convertAndSend(RabbitConfiguration.PAYMENT_EXCHANGE, eventType,
                new RefundEvent(UUID.randomUUID().toString(), eventType, source.eventId(), source.orderId(),
                        payment == null ? null : payment.getId(), payment == null ? BigDecimal.ZERO : payment.getRefundedAmount(),
                        reason, Instant.now()));
    }

    private void publishAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    public record OrderCancelledEvent(String eventId, Long orderId, String reason, Instant occurredAt) { }
    public record PaymentEvent(String eventId, String type, Long paymentId, Long orderId, UUID buyerId,
                               BigDecimal amount, String currency, String status, Instant occurredAt) { }
    public record RefundEvent(String eventId, String type, String causationId, Long orderId, Long paymentId,
                              BigDecimal refundedAmount, String reason, Instant occurredAt) { }

    public record ProcessResult(Payment payment, boolean replay) {
    }
}
