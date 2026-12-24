package tn.esprit.autoloc.order;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Request;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.autoloc.order.client.ListingsClient;
import tn.esprit.autoloc.order.client.PaymentClient;
import tn.esprit.autoloc.order.client.UserClient;
import tn.esprit.autoloc.order.client.dto.*;
import tn.esprit.autoloc.order.domain.entity.OrderOutboxEvent;
import tn.esprit.autoloc.order.domain.enums.OrderStatus;
import tn.esprit.autoloc.order.domain.enums.OutboxStatus;
import tn.esprit.autoloc.order.dto.*;
import tn.esprit.autoloc.order.messaging.OrderEventPublisher;
import tn.esprit.autoloc.order.messaging.event.OrderPaidEvent;
import tn.esprit.autoloc.order.service.OrderOrchestrationService;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrat et de resilience inter-microservices (pairs ONLINE et OFFLINE).
 * Prouve que :
 *  1. Lorsque USER, LISTINGS, PAYMENT sont en ligne, les contrats DTO & appels fonctionnent.
 *  2. Lorsque les pairs ou RabbitMQ sont hors ligne, Order applique Retry (backoff exponentiel),
 *     Circuit Breaker, Saga compensation & Outbox fallback sans jamais planter.
 */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false",
        "resilience4j.retry.configs.default.wait-duration=10ms"
})
@AutoConfigureMockMvc
class OrderResilienceContractTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderOrchestrationService orchestrationService;

    @Autowired
    private OrderEventPublisher eventPublisher;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @MockitoBean
    private UserClient userClient;

    @MockitoBean
    private ListingsClient listingsClient;

    @MockitoBean
    private PaymentClient paymentClient;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void resetCircuitBreakers() {
        circuitBreakerRegistry.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    private RetryableException connectionRefused(String url) {
        Request req = Request.create(Request.HttpMethod.GET, url, Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        return new RetryableException(-1, "Connection refused: " + url, Request.HttpMethod.GET, (Long) null, req);
    }

    @Test
    void onlinePeers_fullCheckoutContract_succeedsAndPublishesEvent() throws Exception {
        UUID buyerId = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();

        when(userClient.getUserById(buyerId)).thenReturn(UserDto.builder()
                .uuid(buyerId).firstName("Emir").lastName("Kefi").email("emir@autohub.tn")
                .active(true).suspended(false).build());
        when(listingsClient.getListingById(1001L)).thenReturn(ListingDto.builder()
                .id(1001L).sellerId(sellerId.toString()).titre("Plaquettes de frein Bosch")
                .prix(new BigDecimal("145.00")).stock(10).stockReserve(1).build());
        when(listingsClient.reserveStock(eq(1001L), any())).thenReturn(StockReservationResponse.builder()
                .reservationId("RES-1001").annonceId(1001L).quantite(2).statut("RESERVED").build());
        when(paymentClient.processPayment(any())).thenReturn(PaymentResponse.builder()
                .id(77L).status("SUCCESS").method("CARD").amount(new BigDecimal("290.00")).build());

        CheckoutOrderRequest req = CheckoutOrderRequest.builder()
                .buyerId(buyerId)
                .paymentMethod("CARD")
                .items(List.of(new CartItemRequest(1001L, 2)))
                .build();

        mockMvc.perform(post("/api/orders/checkout")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_BUYER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sagaOutcome").value("COMPLETED"))
                .andExpect(jsonPath("$.order.status").value("PAID"))
                .andExpect(jsonPath("$.order.totalAmount").value(290.00))
                .andExpect(jsonPath("$.buyer.email").value("emir@autohub.tn"));

        verify(rabbitTemplate, atLeastOnce()).convertAndSend(anyString(), eq("order.paid"), any(OrderPaidEvent.class));
    }

    @Test
    void transientFailure_exponentialRetryRecoversAutomatically() throws Exception {
        UUID buyerId = UUID.randomUUID();
        ListingDto listing = ListingDto.builder()
                .id(1002L).sellerId(UUID.randomUUID().toString()).titre("Filtre a huile Mann")
                .prix(new BigDecimal("35.00")).stock(8).stockReserve(0).build();

        // Fail once with connection refused, then succeed on retry #2
        when(listingsClient.getListingById(1002L))
                .thenThrow(connectionRefused("http://localhost:8083/api/listings/1002"))
                .thenReturn(listing);

        mockMvc.perform(post("/api/carts/buyer/" + buyerId + "/items/validated")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_BUYER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CartItemRequest(1002L, 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.listingTitle").value("Filtre a huile Mann"))
                .andExpect(jsonPath("$.totalQuantityInCart").value(2));

        verify(listingsClient, times(2)).getListingById(1002L);
    }

    @Test
    void offlineUserService_retriesThenFallsBackToGuestProfileGracefully() {
        UUID buyerId = UUID.randomUUID();
        when(userClient.getUserById(buyerId))
                .thenThrow(connectionRefused("http://localhost:8081/api/users/uuid/" + buyerId));

        BuyerOrderSummaryResponse summary = orchestrationService.getBuyerOrderSummary(buyerId);

        assertThat(summary.getBuyer()).isNotNull();
        assertThat(summary.getBuyer().getEmail()).isEqualTo("guest@autohub.tn");
        assertThat(summary.getBuyer().isActive()).isTrue();
        // Verify bounded retries (max-attempts=3) happened before fallback
        verify(userClient, times(3)).getUserById(buyerId);
    }

    @Test
    void offlineListingsService_returns503AndOpensCircuitBreakerWhileOrderStaysHealthy() throws Exception {
        UUID buyerId = UUID.randomUUID();
        when(listingsClient.getListingById(1003L))
                .thenThrow(connectionRefused("http://localhost:8083/api/listings/1003"));

        // Trigger enough failures to open the circuit breaker (minimum-number-of-calls=3)
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/carts/buyer/" + buyerId + "/items/validated")
                            .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_BUYER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new CartItemRequest(1003L, 1))))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.fallback").value(true));
        }

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("listingsService");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // Order MS liveness probe remains UP even while peer circuit is OPEN
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void offlinePaymentService_triggersSagaCompensationWithoutCrashingOrder() {
        UUID buyerId = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();

        when(userClient.getUserById(buyerId)).thenReturn(UserDto.builder()
                .uuid(buyerId).firstName("Ali").lastName("Test").email("ali@autohub.tn")
                .active(true).suspended(false).build());
        when(listingsClient.getListingById(1004L)).thenReturn(ListingDto.builder()
                .id(1004L).sellerId(sellerId.toString()).titre("Alternateur Valeo")
                .prix(new BigDecimal("390.00")).stock(5).stockReserve(0).build());
        when(listingsClient.reserveStock(eq(1004L), any())).thenReturn(StockReservationResponse.builder()
                .reservationId("RES-1004").annonceId(1004L).quantite(1).statut("RESERVED").build());
        when(paymentClient.processPayment(any()))
                .thenThrow(connectionRefused("http://localhost:8087/api/payments"));

        CheckoutOrderResponse response = orchestrationService.checkout(CheckoutOrderRequest.builder()
                .buyerId(buyerId)
                .paymentMethod("CARD")
                .items(List.of(new CartItemRequest(1004L, 1)))
                .build());

        assertThat(response.getSagaOutcome()).isEqualTo("COMPENSATED_PAYMENT_UNAVAILABLE");
        assertThat(response.getOrder().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(listingsClient, atLeastOnce()).releaseReservation("RES-1004");
    }

    @Test
    void offlineRabbitMQ_storesEventInOutboxWithoutCrashing() {
        doThrow(new AmqpConnectException(new ConnectException("RabbitMQ offline")))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        OrderOutboxEvent outbox = eventPublisher.publishOrderPaid(OrderPaidEvent.builder()
                .orderId(42L)
                .buyerId(UUID.randomUUID())
                .totalAmount(new BigDecimal("199.00"))
                .paymentMethod("CARD")
                .itemCount(1)
                .occurredAt(LocalDateTime.now())
                .build());

        assertThat(outbox.getId()).isNotNull();
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(outbox.getEventType()).isEqualTo("OrderPaid");
    }
}
