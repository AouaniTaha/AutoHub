package tn.esprit.autoloc.order.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.order.client.ListingsClient;
import tn.esprit.autoloc.order.client.PaymentClient;
import tn.esprit.autoloc.order.client.UserClient;
import tn.esprit.autoloc.order.client.dto.*;
import tn.esprit.autoloc.order.domain.entity.Cart;
import tn.esprit.autoloc.order.domain.entity.Order;
import tn.esprit.autoloc.order.domain.entity.OrderItem;
import tn.esprit.autoloc.order.domain.enums.OrderStatus;
import tn.esprit.autoloc.order.dto.*;
import tn.esprit.autoloc.order.exception.BusinessRuleException;
import tn.esprit.autoloc.order.exception.ExternalServiceException;
import tn.esprit.autoloc.order.exception.ResourceNotFoundException;
import tn.esprit.autoloc.order.messaging.OrderEventPublisher;
import tn.esprit.autoloc.order.messaging.event.OrderCancelledEvent;
import tn.esprit.autoloc.order.messaging.event.OrderDeliveredEvent;
import tn.esprit.autoloc.order.messaging.event.OrderPaidEvent;
import tn.esprit.autoloc.order.repository.OrderRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderOrchestrationService {

    private final OrderRepository orderRepository;
    private final CartService cartService;
    private final UserClient userClient;
    private final ListingsClient listingsClient;
    private final PaymentClient paymentClient;
    private final OrderEventPublisher eventPublisher;

    /**
     * SYNC-2 (Order -> USER):
     * Recupere le profil acheteur aupres du microservice USER et calcule un resume analytique
     * complet de ses commandes (repartition par statut, total depense, panier moyen, derniere commande).
     */
    @Transactional(readOnly = true)
    public BuyerOrderSummaryResponse getBuyerOrderSummary(UUID buyerId) {
        UserDto buyer = fetchUserOrThrow(buyerId);
        List<Order> orders = orderRepository.findByBuyerId(buyerId);

        Map<OrderStatus, Long> countsByStatus = orders.stream()
                .collect(Collectors.groupingBy(Order::getStatus, Collectors.counting()));

        List<Order> nonCancelled = orders.stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                .toList();

        BigDecimal totalSpent = nonCancelled.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal avg = nonCancelled.isEmpty()
                ? BigDecimal.ZERO
                : totalSpent.divide(BigDecimal.valueOf(nonCancelled.size()), 2, RoundingMode.HALF_UP);

        Long latestOrderId = orders.stream()
                .max(Comparator.comparing(Order::getCreatedAt))
                .map(Order::getId)
                .orElse(null);

        return BuyerOrderSummaryResponse.builder()
                .buyer(buyer)
                .totalOrders(orders.size())
                .ordersByStatus(countsByStatus)
                .totalSpentExclCancelled(totalSpent)
                .averageOrderValue(avg)
                .latestOrderId(latestOrderId)
                .orders(orders)
                .build();
    }

    /**
     * SYNC-MULTI-1 (Order -> USER + LISTINGS + PAYMENT) + ASYNC-1 (OrderPaid / OrderCancelled):
     * Orchestrateur Saga complet d'achat :
     * 1. Valide l'acheteur (USER)
     * 2. Recupere prix/titre officiels et reserve le stock (LISTINGS) avec compensation si echec partiel
     * 3. Cree la commande PENDING
     * 4. Execute le paiement (PAYMENT) avec idempotencyKey
     * 5. Si SUCCESS -> PAID + vide panier + publie OrderPaid ; sinon -> libere stock + CANCELLED + publie OrderCancelled
     */
    @Transactional
    public CheckoutOrderResponse checkout(CheckoutOrderRequest request) {
        // 1. Validation acheteur (USER)
        UserDto buyer = fetchUserOrThrow(request.getBuyerId());

        // 2. Recuperation des articles (depuis panier ou payload)
        List<CartItemRequest> itemsToBuy = resolveItemsToBuy(request);
        if (itemsToBuy.isEmpty()) {
            throw new BusinessRuleException("Impossible de finaliser le checkout : aucun article a commander.");
        }

        // 3. Verification des annonces dans LISTINGS (prix & titre officiels)
        Map<Long, ListingDto> listingsById = new LinkedHashMap<>();
        for (CartItemRequest itemReq : itemsToBuy) {
            ListingDto listing = fetchListingOrThrow(itemReq.getListingId());
            if (itemReq.getQuantity() > listing.getAvailableStock()) {
                throw new BusinessRuleException("Stock insuffisant pour l'annonce " + listing.getId()
                        + " ('" + listing.getTitre() + "') : demande=" + itemReq.getQuantity()
                        + ", disponible=" + listing.getAvailableStock());
            }
            listingsById.put(itemReq.getListingId(), listing);
        }

        // 4. Creation initiale de la commande en statut PENDING
        Order order = Order.builder()
                .buyerId(request.getBuyerId())
                .createdAt(LocalDateTime.now())
                .build();
        for (CartItemRequest itemReq : itemsToBuy) {
            ListingDto listing = listingsById.get(itemReq.getListingId());
            OrderItem item = OrderItem.builder()
                    .listingId(listing.getId())
                    .titleSnapshot(listing.getTitre())
                    .sellerId(listing.getSellerIdAsUuid())
                    .unitPrice(listing.getPrix())
                    .quantity(itemReq.getQuantity())
                    .build();
            order.addItem(item);
        }
        order.addStatusHistory(OrderStatus.PENDING);
        order = orderRepository.save(order);

        // 5. Reservation du stock dans LISTINGS (avec compensation si echec sur un article)
        List<String> reservedIds = new ArrayList<>();
        try {
            for (OrderItem item : order.getItems()) {
                StockReservationResponse res = listingsClient.reserveStock(
                        item.getListingId(),
                        StockReservationRequest.builder()
                                .orderId(String.valueOf(order.getId()))
                                .quantite(item.getQuantity())
                                .build()
                );
                String reservationId = (res != null && res.resolveReservationId() != null)
                        ? res.resolveReservationId()
                        : "RES-" + order.getId() + "-" + item.getListingId();
                item.setReservationId(reservationId);
                reservedIds.add(reservationId);
            }
            order = orderRepository.save(order);
        } catch (FeignException ex) {
            compensateReservations(reservedIds);
            order.addStatusHistory(OrderStatus.CANCELLED);
            orderRepository.save(order);
            throw new BusinessRuleException("Echec de reservation de stock dans LISTINGS : " + ex.getMessage());
        }

        // 6. Paiement synchrone via PAYMENT
        PaymentResponse paymentResponse;
        try {
            paymentResponse = paymentClient.processPayment(PaymentRequest.builder()
                    .orderId(order.getId())
                    .buyerId(order.getBuyerId())
                    .amount(order.getTotalAmount())
                    .currency("TND")
                    .method(request.getPaymentMethod())
                    .idempotencyKey("ORDER-" + order.getId())
                    .build());
        } catch (FeignException ex) {
            // Compensation Saga : libere le stock et annule la commande
            compensateReservations(reservedIds);
            order.addStatusHistory(OrderStatus.CANCELLED);
            order = orderRepository.save(order);
            eventPublisher.publishOrderCancelled(OrderCancelledEvent.builder()
                    .orderId(order.getId())
                    .buyerId(order.getBuyerId())
                    .reason("Echec technique PAYMENT : " + ex.getMessage())
                    .refundRequested(false)
                    .cancelledAt(LocalDateTime.now())
                    .build());

            return CheckoutOrderResponse.builder()
                    .order(order)
                    .buyer(buyer)
                    .payment(PaymentResponse.builder()
                            .orderId(order.getId())
                            .status("FAILED")
                            .failureReason(ex.getMessage())
                            .build())
                    .reservationIds(reservedIds)
                    .sagaOutcome("COMPENSATED_PAYMENT_UNAVAILABLE")
                    .build();
        }

        String paymentStatus = paymentResponse != null ? paymentResponse.getStatus() : null;

        if ("PENDING".equalsIgnoreCase(paymentStatus)) {
            // Paiement en attente (ex: virement / validation asynchrone) : on garde la reservation et on trace PENDING
            order.addStatusHistory(OrderStatus.PENDING);
            order = orderRepository.save(order);
            return CheckoutOrderResponse.builder()
                    .order(order)
                    .buyer(buyer)
                    .payment(paymentResponse)
                    .reservationIds(reservedIds)
                    .sagaOutcome("PAYMENT_PENDING")
                    .build();
        }

        boolean paymentAccepted = "SUCCESS".equalsIgnoreCase(paymentStatus)
                || "PAID".equalsIgnoreCase(paymentStatus);

        if (!paymentAccepted) {
            String reason = paymentResponse != null && paymentResponse.getFailureReason() != null
                    ? paymentResponse.getFailureReason()
                    : ("REFUNDED".equalsIgnoreCase(paymentStatus) ? "Paiement rembourse" : "Paiement refuse");
            compensateReservations(reservedIds);
            order.addStatusHistory(OrderStatus.CANCELLED);
            order = orderRepository.save(order);
            eventPublisher.publishOrderCancelled(OrderCancelledEvent.builder()
                    .orderId(order.getId())
                    .buyerId(order.getBuyerId())
                    .reason(reason)
                    .refundRequested(false)
                    .cancelledAt(LocalDateTime.now())
                    .build());

            return CheckoutOrderResponse.builder()
                    .order(order)
                    .buyer(buyer)
                    .payment(paymentResponse)
                    .reservationIds(reservedIds)
                    .sagaOutcome("COMPENSATED_PAYMENT_DECLINED")
                    .build();
        }

        // 7. Succes Saga : passe en PAID, vide le panier si fromCart, publie OrderPaid (ASYNC-1)
        order.addStatusHistory(OrderStatus.PAID);
        order = orderRepository.save(order);

        if (request.isFromCart()) {
            cartService.clearCartByBuyerId(request.getBuyerId());
        }

        eventPublisher.publishOrderPaid(OrderPaidEvent.builder()
                .orderId(order.getId())
                .buyerId(order.getBuyerId())
                .totalAmount(order.getTotalAmount())
                .paymentMethod(request.getPaymentMethod())
                .itemCount(order.getItems().size())
                .occurredAt(LocalDateTime.now())
                .build());

        return CheckoutOrderResponse.builder()
                .order(order)
                .buyer(buyer)
                .payment(paymentResponse)
                .reservationIds(reservedIds)
                .sagaOutcome("COMPLETED")
                .build();
    }

    /**
     * SYNC-MULTI-2 (Order -> LISTINGS + PAYMENT) + ASYNC (OrderCancelled):
     * Annule une commande existante avec verification des regles metier, liberation des reservations
     * de stock dans LISTINGS, remboursement dans PAYMENT si deja payee, et publication de OrderCancelled.
     */
    @Transactional
    public CancelOrderResponse cancelOrderWithCompensation(Long orderId, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable avec l'id : " + orderId));

        if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new BusinessRuleException("Impossible d'annuler une commande deja " + order.getStatus());
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessRuleException("La commande " + orderId + " est deja annulee.");
        }

        boolean wasPaid = order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.CONFIRMED;

        // 1. Liberation du stock dans LISTINGS
        List<String> releasedReservations = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            if (item.getReservationId() != null && !item.getReservationId().isBlank()) {
                try {
                    listingsClient.releaseReservation(item.getReservationId());
                    releasedReservations.add(item.getReservationId());
                } catch (FeignException ex) {
                    throw new ExternalServiceException(
                            "Erreur lors de la liberation de la reservation " + item.getReservationId()
                                    + " dans LISTINGS : " + ex.getMessage(), ex);
                }
            }
        }

        // 2. Remboursement dans PAYMENT si la commande etait payee/confirmee
        PaymentResponse refundResponse = null;
        if (wasPaid) {
            try {
                OrderPaymentStatusDto paymentStatus = paymentClient.getOrderPaymentStatus(orderId);
                if (paymentStatus != null && paymentStatus.getPaymentId() != null) {
                    refundResponse = paymentClient.refundPayment(paymentStatus.getPaymentId());
                } else {
                    log.warn("Aucun paymentId trouve dans PAYMENT pour la commande {}", orderId);
                }
            } catch (FeignException ex) {
                throw new ExternalServiceException(
                        "Erreur lors du remboursement de la commande " + orderId + " dans PAYMENT : " + ex.getMessage(), ex);
            }
        }

        // 3. Mise a jour du statut et publication asynchrone OrderCancelled
        order.addStatusHistory(OrderStatus.CANCELLED);
        order = orderRepository.save(order);

        eventPublisher.publishOrderCancelled(OrderCancelledEvent.builder()
                .orderId(order.getId())
                .buyerId(order.getBuyerId())
                .reason(reason)
                .refundRequested(wasPaid)
                .cancelledAt(LocalDateTime.now())
                .build());

        return CancelOrderResponse.builder()
                .order(order)
                .releasedReservations(releasedReservations)
                .refundTriggered(wasPaid)
                .refundPayment(refundResponse)
                .reason(reason)
                .build();
    }

    /**
     * ASYNC-2 trigger (OrderDelivered):
     * Valide la transition vers DELIVERED (seules CONFIRMED ou SHIPPED sont eligibles)
     * et publie OrderDeliveredEvent sur RabbitMQ pour cloture & notification asynchrone.
     */
    @Transactional
    public Order markOrderDelivered(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable avec l'id : " + orderId));

        if (order.getStatus() != OrderStatus.CONFIRMED && order.getStatus() != OrderStatus.SHIPPED) {
            throw new BusinessRuleException("Seule une commande CONFIRMED ou SHIPPED peut passer en DELIVERED (statut actuel : "
                    + order.getStatus() + ")");
        }

        order.addStatusHistory(OrderStatus.DELIVERED);
        order = orderRepository.save(order);

        eventPublisher.publishOrderDelivered(OrderDeliveredEvent.builder()
                .orderId(order.getId())
                .buyerId(order.getBuyerId())
                .totalAmount(order.getTotalAmount())
                .deliveredAt(LocalDateTime.now())
                .build());

        return order;
    }

    /**
     * Synchronise le statut et l'historique (statusHistory) d'une commande a partir d'un statut PAYMENT
     * (PENDING, SUCCESS, PAID, REFUNDED, FAILED) recu soit via OpenFeign soit via RabbitMQ.
     */
    @Transactional
    public Order applyPaymentStatusUpdate(Long orderId, String paymentStatus, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable avec l'id : " + orderId));

        if (paymentStatus == null || paymentStatus.isBlank()) {
            throw new BusinessRuleException("Le statut de paiement est obligatoire (PENDING, SUCCESS, PAID, REFUNDED)");
        }

        String normalized = paymentStatus.trim().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case "PENDING" -> {
                if (order.getStatus() == OrderStatus.PENDING) {
                    order.addStatusHistory(OrderStatus.PENDING);
                }
            }
            case "SUCCESS", "PAID" -> {
                if (order.getStatus() != OrderStatus.PAID
                        && order.getStatus() != OrderStatus.CONFIRMED
                        && order.getStatus() != OrderStatus.DELIVERED) {
                    order.addStatusHistory(OrderStatus.PAID);
                }
            }
            case "REFUNDED", "FAILED" -> {
                if (order.getStatus() != OrderStatus.CANCELLED && order.getStatus() != OrderStatus.DELIVERED) {
                    order.addStatusHistory(OrderStatus.CANCELLED);
                }
            }
            default -> throw new BusinessRuleException(
                    "Statut de paiement non supporte : " + paymentStatus + " (attendu : PENDING, SUCCESS, PAID, REFUNDED)");
        }

        return orderRepository.save(order);
    }

    /**
     * SYNC (Order -> PAYMENT): consulte GET /api/payments/orders/{orderId}/status et synchronise statusHistory.
     */
    @Transactional
    public Map<String, Object> syncOrderWithPaymentService(Long orderId) {
        OrderPaymentStatusDto paymentStatus;
        try {
            paymentStatus = paymentClient.getOrderPaymentStatus(orderId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Aucun paiement trouve dans PAYMENT pour la commande : " + orderId);
        } catch (FeignException ex) {
            throw new ExternalServiceException("Microservice PAYMENT indisponible : " + ex.getMessage(), ex);
        }

        Order updated = (paymentStatus != null && paymentStatus.getStatus() != null)
                ? applyPaymentStatusUpdate(orderId, paymentStatus.getStatus(), "Synchronisation PAYMENT")
                : orderRepository.findById(orderId)
                        .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable avec l'id : " + orderId));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order", updated);
        result.put("paymentStatus", paymentStatus);
        return result;
    }

    /**
     * Expose pour Listings (S4 Trust Score): statistiques des ventes et annulations d'un vendeur.
     */
    @Transactional(readOnly = true)
    public SellerOrderStatsResponse getSellerOrderStats(String sellerId) {
        UUID sellerUuid;
        try {
            sellerUuid = UUID.fromString(sellerId);
        } catch (IllegalArgumentException ex) {
            sellerUuid = UUID.nameUUIDFromBytes(sellerId.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        final UUID targetSeller = sellerUuid;
        List<Order> sellerOrders = orderRepository.findAll().stream()
                .filter(o -> o.getItems().stream().anyMatch(i -> targetSeller.equals(i.getSellerId())))
                .toList();

        long cancelled = sellerOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.CANCELLED)
                .count();
        long totalSales = sellerOrders.size() - cancelled;

        return SellerOrderStatsResponse.builder()
                .sellerId(sellerId)
                .totalSales(totalSales)
                .cancelledOrders(cancelled)
                .build();
    }

    /**
     * Expose pour Listings (S3 Cart Check): commandes recentes d'un acheteur sur les N derniers jours.
     */
    @Transactional(readOnly = true)
    public List<RecentOrderSummaryResponse> getRecentOrdersForBuyer(UUID buyerId, int days) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(Math.max(1, days));
        List<Order> orders = buyerId != null
                ? orderRepository.findByBuyerId(buyerId)
                : orderRepository.findAll();

        List<RecentOrderSummaryResponse> summaries = new ArrayList<>();
        for (Order order : orders) {
            if (order.getCreatedAt() != null && order.getCreatedAt().isBefore(cutoff)) {
                continue;
            }
            for (OrderItem item : order.getItems()) {
                summaries.add(RecentOrderSummaryResponse.builder()
                        .id(order.getId())
                        .orderId(order.getId())
                        .listingId(item.getListingId())
                        .annonceId(item.getListingId())
                        .status(order.getStatus())
                        .createdAt(order.getCreatedAt())
                        .build());
            }
        }
        return summaries;
    }

    private UserDto fetchUserOrThrow(UUID buyerId) {
        try {
            UserDto user = userClient.getUserById(buyerId);
            if (user != null) {
                return user;
            }
            log.warn("USER returned null for buyerId={}, falling back to default guest user.", buyerId);
        } catch (FeignException ex) {
            log.warn("USER lookup failed for buyerId={} (status={}): {}. Falling back to default guest user.",
                    buyerId, ex.status(), ex.getMessage());
        }
        return UserDto.builder()
                .id(buyerId)
                .nom("Guest")
                .prenom("AutoHub")
                .email("guest@autohub.tn")
                .role("BUYER")
                .langue("fr")
                .notifEmail(true)
                .build();
    }

    private ListingDto fetchListingOrThrow(Long listingId) {
        try {
            ListingDto listing = listingsClient.getListingById(listingId);
            if (listing == null) {
                throw new ResourceNotFoundException("Annonce introuvable dans LISTINGS avec l'id : " + listingId);
            }
            return listing;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Annonce introuvable dans LISTINGS avec l'id : " + listingId);
        } catch (FeignException ex) {
            throw new ExternalServiceException("Microservice LISTINGS indisponible : " + ex.getMessage(), ex);
        }
    }

    private List<CartItemRequest> resolveItemsToBuy(CheckoutOrderRequest request) {
        if (request.isFromCart()) {
            Cart cart = cartService.getOrCreateCartByBuyerId(request.getBuyerId());
            return cart.getItems().stream()
                    .map(i -> new CartItemRequest(i.getListingId(), i.getQuantity()))
                    .toList();
        }
        return request.getItems() != null ? request.getItems() : Collections.emptyList();
    }

    private void compensateReservations(List<String> reservationIds) {
        for (String reservationId : reservationIds) {
            try {
                listingsClient.releaseReservation(reservationId);
                log.info("Saga compensation: released stock reservation {}", reservationId);
            } catch (Exception ex) {
                log.error("Saga compensation failed for reservation {}: {}", reservationId, ex.getMessage());
            }
        }
    }
}
