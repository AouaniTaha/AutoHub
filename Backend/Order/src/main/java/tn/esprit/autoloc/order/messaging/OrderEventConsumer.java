package tn.esprit.autoloc.order.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.order.domain.entity.Order;
import tn.esprit.autoloc.order.domain.entity.OrderAsyncAuditLog;
import tn.esprit.autoloc.order.domain.entity.OrderOutboxEvent;
import tn.esprit.autoloc.order.domain.enums.OrderStatus;
import tn.esprit.autoloc.order.domain.enums.OutboxStatus;
import tn.esprit.autoloc.order.messaging.event.ListingChangedEvent;
import tn.esprit.autoloc.order.messaging.event.OrderCancelledEvent;
import tn.esprit.autoloc.order.messaging.event.OrderDeliveredEvent;
import tn.esprit.autoloc.order.messaging.event.OrderPaidEvent;
import tn.esprit.autoloc.order.messaging.event.PaymentStatusEvent;
import tn.esprit.autoloc.order.repository.OrderAsyncAuditLogRepository;
import tn.esprit.autoloc.order.repository.OrderOutboxEventRepository;
import tn.esprit.autoloc.order.repository.OrderRepository;
import tn.esprit.autoloc.order.service.CartService;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventConsumer {

    private final OrderRepository orderRepository;
    private final OrderOutboxEventRepository outboxRepository;
    private final OrderAsyncAuditLogRepository auditLogRepository;
    private final CartService cartService;

    /**
     * ASYNC-1: Consomme OrderPaidEvent -> transition idempotente PAID -> CONFIRMED + audit + mise a jour outbox.
     */
    @RabbitListener(queues = "${app.rabbitmq.queue.order-paid:order.paid.queue}")
    @Transactional
    public void handleOrderPaid(OrderPaidEvent event) {
        log.info("[ASYNC-1] Received OrderPaidEvent for orderId={}", event.getOrderId());

        Order order = orderRepository.findById(event.getOrderId()).orElse(null);
        String summary;
        if (order != null && order.getStatus() == OrderStatus.PAID) {
            order.addStatusHistory(OrderStatus.CONFIRMED);
            orderRepository.save(order);
            summary = "Commande #" + order.getId() + " confirmee automatiquement apres paiement ("
                    + event.getTotalAmount() + " via " + event.getPaymentMethod() + ")";
        } else {
            summary = "Traitement idempotent OrderPaid pour commande #" + event.getOrderId()
                    + " (statut=" + (order != null ? order.getStatus() : "INTROUVABLE") + ")";
        }

        markOutboxProcessed(String.valueOf(event.getOrderId()), "OrderPaid");
        auditLogRepository.save(OrderAsyncAuditLog.builder()
                .eventType("OrderPaid")
                .referenceId(String.valueOf(event.getOrderId()))
                .actionSummary(summary)
                .build());
    }

    /**
     * ASYNC-2: Consomme OrderDeliveredEvent -> cloture livraison, ouverture eligibilite avis & audit.
     */
    @RabbitListener(queues = "${app.rabbitmq.queue.order-delivered:order.delivered.queue}")
    @Transactional
    public void handleOrderDelivered(OrderDeliveredEvent event) {
        log.info("[ASYNC-2] Received OrderDeliveredEvent for orderId={}", event.getOrderId());

        String summary = "Livraison cloturee pour commande #" + event.getOrderId()
                + " (acheteur=" + event.getBuyerId() + ", montant=" + event.getTotalAmount()
                + ") - client notifie et eligible pour laisser un avis";

        markOutboxProcessed(String.valueOf(event.getOrderId()), "OrderDelivered");
        auditLogRepository.save(OrderAsyncAuditLog.builder()
                .eventType("OrderDelivered")
                .referenceId(String.valueOf(event.getOrderId()))
                .actionSummary(summary)
                .build());
    }

    /**
     * ASYNC-3: Consomme ListingChangedEvent -> synchronise automatiquement tous les paniers contenant l'annonce
     * (suppression si inactive/stock=0 ou reduction de la quantite au stock disponible) + audit.
     */
    @RabbitListener(queues = "${app.rabbitmq.queue.listing-changed:listing.changed.queue}")
    @Transactional
    public void handleListingChanged(ListingChangedEvent event) {
        log.info("[ASYNC-3] Received ListingChangedEvent for listingId={} (active={}, availableStock={})",
                event.getListingId(), event.isActive(), event.getAvailableStock());

        int affectedCarts = cartService.syncCartsOnListingChange(
                event.getListingId(), event.getAvailableStock(), event.isActive());

        String summary = "Synchronisation paniers pour annonce #" + event.getListingId()
                + " (active=" + event.isActive() + ", stockDispo=" + event.getAvailableStock()
                + ") : " + affectedCarts + " panier(s) ajuste(s)";

        markOutboxProcessed(String.valueOf(event.getListingId()), "ListingChanged");
        auditLogRepository.save(OrderAsyncAuditLog.builder()
                .eventType("ListingChanged")
                .referenceId(String.valueOf(event.getListingId()))
                .actionSummary(summary)
                .build());
    }

    /**
     * Consommateur complementaire pour l'audit des annulations de commandes.
     */
    @RabbitListener(queues = "${app.rabbitmq.queue.order-cancelled:order.cancelled.queue}")
    @Transactional
    public void handleOrderCancelled(OrderCancelledEvent event) {
        log.info("[ASYNC] Received OrderCancelledEvent for orderId={}", event.getOrderId());

        String summary = "Annulation enregistree pour commande #" + event.getOrderId()
                + " (raison='" + event.getReason() + "', remboursement=" + event.isRefundRequested() + ")";

        markOutboxProcessed(String.valueOf(event.getOrderId()), "OrderCancelled");
        auditLogRepository.save(OrderAsyncAuditLog.builder()
                .eventType("OrderCancelled")
                .referenceId(String.valueOf(event.getOrderId()))
                .actionSummary(summary)
                .build());
    }

    /**
     * Consommateur asynchrone des evenements PAYMENT (PENDING, SUCCESS, PAID, REFUNDED).
     * Met a jour le statut et l'historique (statusHistory) de la commande et journalise l'audit.
     */
    @RabbitListener(queues = "${app.rabbitmq.queue.payment-status:order.payment-status.queue}")
    @Transactional
    public void handlePaymentStatus(PaymentStatusEvent event) {
        log.info("[ASYNC-PAYMENT] Received PaymentStatusEvent for orderId={} status={}",
                event.getOrderId(), event.getStatus());

        Order order = event.getOrderId() != null ? orderRepository.findById(event.getOrderId()).orElse(null) : null;
        String summary;

        if (order == null) {
            summary = "Evenement PAYMENT (" + event.getStatus() + ") recu pour commande introuvable #" + event.getOrderId();
        } else if ("PENDING".equalsIgnoreCase(event.getStatus())) {
            if (order.getStatus() == OrderStatus.PENDING) {
                order.addStatusHistory(OrderStatus.PENDING);
                orderRepository.save(order);
            }
            summary = "Paiement PENDING via RabbitMQ pour commande #" + order.getId()
                    + " -> statusHistory mis a jour (PENDING)";
        } else if ("SUCCESS".equalsIgnoreCase(event.getStatus())
                || "PAID".equalsIgnoreCase(event.getStatus())) {
            if (order.getStatus() != OrderStatus.PAID
                    && order.getStatus() != OrderStatus.CONFIRMED
                    && order.getStatus() != OrderStatus.DELIVERED) {
                order.addStatusHistory(OrderStatus.PAID);
                orderRepository.save(order);
            }
            summary = "Paiement " + event.getStatus() + " via RabbitMQ pour commande #" + order.getId()
                    + " -> statusHistory mis a jour (PAID, montant=" + event.getAmount() + ")";
        } else if ("REFUNDED".equalsIgnoreCase(event.getStatus()) || "FAILED".equalsIgnoreCase(event.getStatus())) {
            if (order.getStatus() != OrderStatus.CANCELLED && order.getStatus() != OrderStatus.DELIVERED) {
                order.addStatusHistory(OrderStatus.CANCELLED);
                orderRepository.save(order);
            }
            summary = "Paiement " + event.getStatus() + " via RabbitMQ pour commande #" + order.getId()
                    + " -> statusHistory mis a jour (CANCELLED, raison=" + event.getFailureReason() + ")";
        } else {
            summary = "Statut PAYMENT recu (" + event.getStatus() + ") pour commande #" + order.getId();
        }

        auditLogRepository.save(OrderAsyncAuditLog.builder()
                .eventType("PaymentStatus:" + event.getStatus())
                .referenceId(String.valueOf(event.getOrderId()))
                .actionSummary(summary)
                .build());
    }

    private void markOutboxProcessed(String aggregateId, String eventType) {
        List<OrderOutboxEvent> events = outboxRepository.findByAggregateIdAndEventType(aggregateId, eventType);
        for (OrderOutboxEvent outbox : events) {
            if (outbox.getStatus() != OutboxStatus.PROCESSED) {
                outbox.setStatus(OutboxStatus.PROCESSED);
                outbox.setProcessedAt(LocalDateTime.now());
                outboxRepository.save(outbox);
            }
        }
    }
}
