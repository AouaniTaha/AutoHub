package tn.esprit.autoloc.order;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.autoloc.order.client.ListingsClient;
import tn.esprit.autoloc.order.client.PaymentClient;
import tn.esprit.autoloc.order.client.UserClient;
import tn.esprit.autoloc.order.client.dto.*;
import tn.esprit.autoloc.order.domain.entity.Cart;
import tn.esprit.autoloc.order.domain.entity.Order;
import tn.esprit.autoloc.order.domain.enums.OrderStatus;
import tn.esprit.autoloc.order.dto.*;
import tn.esprit.autoloc.order.exception.BusinessRuleException;
import tn.esprit.autoloc.order.messaging.OrderEventConsumer;
import tn.esprit.autoloc.order.messaging.event.ListingChangedEvent;
import tn.esprit.autoloc.order.messaging.event.OrderDeliveredEvent;
import tn.esprit.autoloc.order.messaging.event.OrderPaidEvent;
import tn.esprit.autoloc.order.repository.OrderAsyncAuditLogRepository;
import tn.esprit.autoloc.order.repository.OrderRepository;
import tn.esprit.autoloc.order.service.CartService;
import tn.esprit.autoloc.order.service.OrderOrchestrationService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class OrderSyncAsyncIntegrationTests {

    @Autowired
    private CartService cartService;

    @Autowired
    private OrderOrchestrationService orchestrationService;

    @Autowired
    private OrderEventConsumer eventConsumer;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderAsyncAuditLogRepository auditLogRepository;

    @MockitoBean
    private UserClient userClient;

    @MockitoBean
    private ListingsClient listingsClient;

    @MockitoBean
    private PaymentClient paymentClient;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void sync1_addValidatedItemToCart_validatesStockWithListings() {
        UUID buyerId = UUID.randomUUID();
        ListingDto listing = ListingDto.builder()
                .id(501L)
                .sellerId(UUID.randomUUID().toString())
                .titre("Disques de frein Brembo")
                .prix(new BigDecimal("180.00"))
                .stock(5)
                .stockReserve(2) // available = 3
                .build();

        when(listingsClient.getListingById(501L)).thenReturn(listing);

        ValidatedCartResponse ok = cartService.addValidatedItemToCart(buyerId, new CartItemRequest(501L, 2));
        assertThat(ok.getTotalQuantityInCart()).isEqualTo(2);
        assertThat(ok.getRemainingAvailableStock()).isEqualTo(1);
        assertThat(ok.getEstimatedLineSubtotal()).isEqualByComparingTo("360.00");

        // Asking for 2 more (total 4 > available 3) must fail with BusinessRuleException
        assertThatThrownBy(() -> cartService.addValidatedItemToCart(buyerId, new CartItemRequest(501L, 2)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Stock insuffisant");
    }

    @Test
    void sync2_getBuyerOrderSummary_aggregatesOrdersWithUserProfile() {
        UUID buyerId = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();

        when(userClient.getUserById(buyerId)).thenReturn(UserDto.builder()
                .uuid(buyerId)
                .lastName("Kefi")
                .firstName("Emir")
                .email("emir@autohub.tn")
                .active(true)
                .suspended(false)
                .build());

        Order paidOrder = Order.builder().buyerId(buyerId).createdAt(LocalDateTime.now()).build();
        paidOrder.addItem(tn.esprit.autoloc.order.domain.entity.OrderItem.builder()
                .listingId(601L).titleSnapshot("Alternateur").sellerId(sellerId)
                .unitPrice(new BigDecimal("300.00")).quantity(1).build());
        paidOrder.addStatusHistory(OrderStatus.PAID);
        orderRepository.save(paidOrder);

        Order cancelledOrder = Order.builder().buyerId(buyerId).createdAt(LocalDateTime.now()).build();
        cancelledOrder.addItem(tn.esprit.autoloc.order.domain.entity.OrderItem.builder()
                .listingId(602L).titleSnapshot("Bougie").sellerId(sellerId)
                .unitPrice(new BigDecimal("50.00")).quantity(2).build());
        cancelledOrder.addStatusHistory(OrderStatus.CANCELLED);
        orderRepository.save(cancelledOrder);

        BuyerOrderSummaryResponse summary = orchestrationService.getBuyerOrderSummary(buyerId);
        assertThat(summary.getBuyer().getEmail()).isEqualTo("emir@autohub.tn");
        assertThat(summary.getTotalOrders()).isEqualTo(2);
        assertThat(summary.getTotalSpentExclCancelled()).isEqualByComparingTo("300.00");
        assertThat(summary.getAverageOrderValue()).isEqualByComparingTo("300.00");
    }

    @Test
    void syncMulti1_checkoutSaga_successAndPaymentFailureCompensation() {
        UUID buyerId = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();

        when(userClient.getUserById(buyerId)).thenReturn(UserDto.builder()
                .uuid(buyerId).lastName("Ben Ali").firstName("Sami").email("sami@autohub.tn")
                .active(true).suspended(false).build());
        when(listingsClient.getListingById(701L)).thenReturn(ListingDto.builder()
                .id(701L).sellerId(sellerId.toString()).titre("Kit Embrayage Valeo")
                .prix(new BigDecimal("420.00")).stock(10).stockReserve(0).build());
        when(listingsClient.reserveStock(eq(701L), any())).thenReturn(StockReservationResponse.builder()
                .reservationId("RES-701").annonceId(701L).quantite(1).statut("RESERVED").build());

        // Case 1: Payment SUCCESS
        when(paymentClient.processPayment(any())).thenReturn(PaymentResponse.builder()
                .id(10L).status("SUCCESS").method("CARD").amount(new BigDecimal("420.00")).build());

        CheckoutOrderResponse success = orchestrationService.checkout(CheckoutOrderRequest.builder()
                .buyerId(buyerId)
                .paymentMethod("CARD")
                .items(List.of(new CartItemRequest(701L, 1)))
                .build());

        assertThat(success.getSagaOutcome()).isEqualTo("COMPLETED");
        assertThat(success.getOrder().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(success.getOrder().getTotalAmount()).isEqualByComparingTo("420.00");
        verify(rabbitTemplate, atLeastOnce()).convertAndSend(anyString(), eq("order.paid"), any(OrderPaidEvent.class));

        // Case 2: Payment DECLINED -> Saga releases stock & marks CANCELLED
        when(paymentClient.processPayment(any())).thenReturn(PaymentResponse.builder()
                .id(11L).status("FAILED").failureReason("Fonds insuffisants").build());

        CheckoutOrderResponse compensated = orchestrationService.checkout(CheckoutOrderRequest.builder()
                .buyerId(buyerId)
                .paymentMethod("CARD")
                .items(List.of(new CartItemRequest(701L, 1)))
                .build());

        assertThat(compensated.getSagaOutcome()).isEqualTo("COMPENSATED_PAYMENT_DECLINED");
        assertThat(compensated.getOrder().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(listingsClient, atLeastOnce()).releaseReservation("RES-701");
    }

    @Test
    void syncMulti2_cancelOrderFull_releasesStockAndRefundsPayment() {
        UUID buyerId = UUID.randomUUID();
        Order order = Order.builder().buyerId(buyerId).createdAt(LocalDateTime.now()).build();
        order.addItem(tn.esprit.autoloc.order.domain.entity.OrderItem.builder()
                .listingId(801L).titleSnapshot("Amortisseur Monroe").sellerId(UUID.randomUUID())
                .unitPrice(new BigDecimal("210.00")).quantity(2).reservationId("RES-801").build());
        order.addStatusHistory(OrderStatus.PAID);
        order = orderRepository.save(order);

        when(paymentClient.getOrderPaymentStatus(order.getId()))
                .thenReturn(OrderPaymentStatusDto.builder().orderId(order.getId()).paymentId(42L).status("PAID").build());
        when(paymentClient.refundPayment(42L))
                .thenReturn(PaymentResponse.builder().id(42L).orderId(order.getId()).status("REFUNDED").build());

        CancelOrderResponse result = orchestrationService.cancelOrderWithCompensation(order.getId(), "Changement d'avis");

        assertThat(result.getOrder().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(result.getReleasedReservations()).containsExactly("RES-801");
        assertThat(result.isRefundTriggered()).isTrue();
        verify(listingsClient).releaseReservation("RES-801");
        verify(paymentClient).getOrderPaymentStatus(order.getId());
        verify(paymentClient).refundPayment(42L);
    }

    @Test
    void async1_async2_async3_consumersExecuteConsistentBusinessLogic() {
        UUID buyerId = UUID.randomUUID();
        Order order = Order.builder().buyerId(buyerId).createdAt(LocalDateTime.now()).build();
        order.addItem(tn.esprit.autoloc.order.domain.entity.OrderItem.builder()
                .listingId(901L).titleSnapshot("Radiateur").sellerId(UUID.randomUUID())
                .unitPrice(new BigDecimal("350.00")).quantity(1).build());
        order.addStatusHistory(OrderStatus.PAID);
        order = orderRepository.save(order);

        // ASYNC-1: OrderPaidEvent transitions PAID -> CONFIRMED
        eventConsumer.handleOrderPaid(OrderPaidEvent.builder()
                .orderId(order.getId()).buyerId(buyerId)
                .totalAmount(order.getTotalAmount()).paymentMethod("CARD").itemCount(1)
                .occurredAt(LocalDateTime.now()).build());

        Order afterPaid = orderRepository.findById(order.getId()).orElseThrow();
        assertThat(afterPaid.getStatus()).isEqualTo(OrderStatus.CONFIRMED);

        // ASYNC-2: deliverOrder + OrderDeliveredEvent
        Order delivered = orchestrationService.markOrderDelivered(order.getId());
        assertThat(delivered.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        eventConsumer.handleOrderDelivered(OrderDeliveredEvent.builder()
                .orderId(order.getId()).buyerId(buyerId)
                .totalAmount(order.getTotalAmount()).deliveredAt(LocalDateTime.now()).build());
        assertThat(auditLogRepository.findByEventTypeOrderByReceivedAtDesc("OrderDelivered")).isNotEmpty();

        // ASYNC-3: ListingChangedEvent removes/adjusts cart items automatically
        UUID cartBuyer = UUID.randomUUID();
        cartService.addItemToCart(cartBuyer, new CartItemRequest(999L, 4));
        eventConsumer.handleListingChanged(ListingChangedEvent.builder()
                .listingId(999L).titre("Batterie").availableStock(2).active(true)
                .changedAt(LocalDateTime.now()).build());

        Cart adjusted = cartService.getOrCreateCartByBuyerId(cartBuyer);
        assertThat(adjusted.getItems()).hasSize(1);
        assertThat(adjusted.getItems().get(0).getQuantity()).isEqualTo(2);

        // Out of stock -> removed from cart
        eventConsumer.handleListingChanged(ListingChangedEvent.builder()
                .listingId(999L).titre("Batterie").availableStock(0).active(false)
                .changedAt(LocalDateTime.now()).build());

        Cart emptied = cartService.getOrCreateCartByBuyerId(cartBuyer);
        assertThat(emptied.getItems()).isEmpty();
    }
}
