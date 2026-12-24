package tn.esprit.autoloc.listings;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.autoloc.listings.client.OrderClient;
import tn.esprit.autoloc.listings.client.PaymentClient;
import tn.esprit.autoloc.listings.client.VehicleClient;
import tn.esprit.autoloc.listings.client.dto.OrderBuyerSummaryDto;
import tn.esprit.autoloc.listings.client.dto.OrderSummaryDto;
import tn.esprit.autoloc.listings.client.dto.SellerOrderStatsDto;
import tn.esprit.autoloc.listings.client.dto.SellerPaymentStatsDto;
import tn.esprit.autoloc.listings.client.dto.VehicleDto;
import tn.esprit.autoloc.listings.dto.CartCheckRequest;
import tn.esprit.autoloc.listings.dto.ReserveRequest;
import tn.esprit.autoloc.listings.dto.StockAlertRequest;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.entity.Compatibilite;
import tn.esprit.autoloc.listings.enums.Etat;
import tn.esprit.autoloc.listings.enums.StatutReservation;
import tn.esprit.autoloc.listings.enums.TypePiece;
import tn.esprit.autoloc.listings.events.BackInStockEvent;
import tn.esprit.autoloc.listings.events.OrderCancelledEvent;
import tn.esprit.autoloc.listings.events.OrderPaidEvent;
import tn.esprit.autoloc.listings.events.OutOfStockEvent;
import tn.esprit.autoloc.listings.events.ReservationExpiredEvent;
import tn.esprit.autoloc.listings.events.StockLowEvent;
import tn.esprit.autoloc.listings.messaging.OrderEventsListener;
import tn.esprit.autoloc.listings.repository.AnnonceRepository;
import tn.esprit.autoloc.listings.repository.ReservationRepository;
import tn.esprit.autoloc.listings.repository.StockAlertRepository;
import tn.esprit.autoloc.listings.service.ReservationExpirationJob;
import tn.esprit.autoloc.listings.service.ReservationService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ListingsSyncAsyncIntegrationTests {

    private static final String EXCHANGE = "autohub.order.exchange";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnnonceRepository annonceRepo;
    @Autowired private ReservationRepository reservationRepo;
    @Autowired private StockAlertRepository stockAlertRepo;
    @Autowired private ReservationService reservationService;
    @Autowired private ReservationExpirationJob expirationJob;
    @Autowired private OrderEventsListener orderEventsListener;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockitoBean private VehicleClient vehicleClient;
    @MockitoBean private OrderClient orderClient;
    @MockitoBean private PaymentClient paymentClient;
    @MockitoBean private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void cleanDb() {
        stockAlertRepo.deleteAll();
        reservationRepo.deleteAll();
        annonceRepo.deleteAll();
        reset(vehicleClient, orderClient, paymentClient, rabbitTemplate);
    }

    // =========================================================================
    // S1 : Publication d'une annonce (Listings -> Order, User factice)
    // =========================================================================

    @Test
    void s1_verifiedSellerPublishesOemPart_succeeds() throws Exception {
        when(orderClient.sellerStats("seller-1"))
                .thenReturn(new SellerOrderStatsDto(12, 0));

        Annonce body = buildAnnonce("seller-1", "Filtre a huile OEM", "filtre-a-huile",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("45.00"), 10, "Tunis");

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.visible").value(true))
                .andExpect(jsonPath("$.stockReserve").value(0));
    }

    @Test
    void s1_unverifiedSellerOemRejected_andQuotaAndCancellationEnforced() throws Exception {
        when(orderClient.sellerStats("seller-unv"))
                .thenReturn(new SellerOrderStatsDto(2, 0));

        // OEM forbidden for unverified seller
        Annonce oem = buildAnnonce("seller-unv", "Disque OEM", "freinage",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("120.00"), 3, "Tunis");
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(oem)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("OEM_REQUIRES_VERIFIED_SELLER")));

        // Quota unverified = 5 active listings; 6th should fail with 409
        for (int i = 0; i < 5; i++) {
            annonceRepo.save(buildAnnonce("seller-unv", "Piece " + i, "cat-" + i,
                    Etat.OCCASION, TypePiece.AFTERMARKET, new BigDecimal("30.00"), 4, "Sfax"));
        }
        Annonce sixth = buildAnnonce("seller-unv", "Piece 6", "cat-6",
                Etat.OCCASION, TypePiece.AFTERMARKET, new BigDecimal("30.00"), 4, "Sfax");
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sixth)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("QUOTA_EXCEEDED")));

        // High cancellation rate in Order (> 30% on >= 5 orders) -> 403
        when(orderClient.sellerStats("seller-risky"))
                .thenReturn(new SellerOrderStatsDto(3, 5));
        Annonce risky = buildAnnonce("seller-risky", "Piece Risquee", "cat-risk",
                Etat.OCCASION, TypePiece.AFTERMARKET, new BigDecimal("30.00"), 4, "Tunis");
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(risky)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("HIGH_CANCELLATION_RATE")));
    }

    @Test
    void s1_inactiveNonSellerUnknownAndServiceDown_returnExpectedStatuses() throws Exception {
        when(orderClient.sellerStats("down-1")).thenThrow(new RuntimeException("Connection refused"));

        Annonce base = buildAnnonce("inactive-1", "Piece", "cat", Etat.NEUF, TypePiece.AFTERMARKET,
                new BigDecimal("20.00"), 2, "Tunis");

        mockMvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(base)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("SELLER_NOT_ACTIVE")));

        base.setSellerId("buyer-only");
        mockMvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(base)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("NOT_A_SELLER")));

        base.setSellerId("missing-1");
        mockMvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(base)))
                .andExpect(status().isNotFound());

        base.setSellerId("down-1");
        mockMvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(base)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sellerId").value("down-1"));
    }

    // =========================================================================
    // S2 : Recherche de pieces compatibles pour un vehicule (Listings -> Vehicle)
    // =========================================================================

    @Test
    void s2_forVehicle_ranksCompatibleVisiblePartsByScoreThenPrice() throws Exception {
        when(vehicleClient.getById("veh-1"))
                .thenReturn(new VehicleDto("veh-1", "Peugeot", "208", 2020, "buyer-1"));

        // Best score: OEM (+30) + NEUF (+30) + stock>=5 (+5) + same ville Tunis (+10) = 75
        Annonce best = saveCompatibleAnnonce("s1", "Filtre OEM Neuf Tunis", "filtre-a-huile",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("60.00"), 6, "Tunis", true, "Peugeot", "208", 2018, 2023);
        // Same score 75, cheaper price -> should rank FIRST
        Annonce bestCheaper = saveCompatibleAnnonce("s2", "Filtre OEM Neuf Tunis Promo", "filtre-a-huile",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("50.00"), 8, "Tunis", true, "Peugeot", "208", 2019, 2022);
        // Lower score: AFTERMARKET (+10) + OCCASION (+15) = 25
        Annonce lower = saveCompatibleAnnonce("s3", "Filtre Aftermarket", "filtre-a-huile",
                Etat.OCCASION, TypePiece.AFTERMARKET, new BigDecimal("15.00"), 2, "Sousse", true, "Peugeot", "208", 2015, 2025);
        // Hidden (out of stock) -> excluded
        saveCompatibleAnnonce("s4", "Filtre Rupture", "filtre-a-huile",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("40.00"), 0, "Tunis", false, "Peugeot", "208", 2018, 2023);
        // Incompatible year -> excluded
        saveCompatibleAnnonce("s5", "Filtre Ancien", "filtre-a-huile",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("40.00"), 10, "Tunis", true, "Peugeot", "208", 2010, 2015);

        mockMvc.perform(get("/api/listings/for-vehicle/veh-1")
                        .param("categorie", "filtre-a-huile")
                        .param("ville", "Tunis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.content[0].annonce.id").value(bestCheaper.getId()))
                .andExpect(jsonPath("$.content[0].score").value(75))
                .andExpect(jsonPath("$.content[1].annonce.id").value(best.getId()))
                .andExpect(jsonPath("$.content[1].score").value(75))
                .andExpect(jsonPath("$.content[2].annonce.id").value(lower.getId()))
                .andExpect(jsonPath("$.content[2].score").value(25));
    }

    // =========================================================================
    // S3 : Verification de panier (Listings -> Vehicle + Order, User factice)
    // =========================================================================

    @Test
    void s3_cartCheck_evaluatesAllVerdictsAndDegradedMode() throws Exception {
        when(vehicleClient.getById("veh-1"))
                .thenReturn(new VehicleDto("veh-1", "Renault", "Clio", 2021, "other-owner"));

        Annonce okPart = saveCompatibleAnnonce("seller-A", "Plaquettes avant", "freinage-avant",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("80.00"), 5, "Tunis", true, "Renault", "Clio", 2019, 2024);
        Annonce dupCategory = saveCompatibleAnnonce("seller-B", "Plaquettes sport", "freinage-avant",
                Etat.NEUF, TypePiece.AFTERMARKET, new BigDecimal("70.00"), 5, "Tunis", true, "Renault", "Clio", 2019, 2024);
        Annonce selfBuy = saveCompatibleAnnonce("buyer-1", "Bougie", "allumage",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("25.00"), 5, "Tunis", true, "Renault", "Clio", 2019, 2024);
        Annonce incompatible = saveCompatibleAnnonce("seller-A", "Courroie BMW", "distribution",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("90.00"), 5, "Tunis", true, "BMW", "Serie 3", 2018, 2023);
        Annonce lowStock = saveCompatibleAnnonce("seller-A", "Filtre air", "filtre-air",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("30.00"), 1, "Tunis", true, "Renault", "Clio", 2019, 2024);
        Annonce hidden = saveCompatibleAnnonce("seller-A", "Batterie", "batterie",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("200.00"), 0, "Tunis", false, "Renault", "Clio", 2019, 2024);
        Annonce recentlyOrderedPart = saveCompatibleAnnonce("seller-A", "Essuie-glace", "essuie-glace",
                Etat.NEUF, TypePiece.AFTERMARKET, new BigDecimal("20.00"), 5, "Tunis", true, "Renault", "Clio", 2019, 2024);

        when(orderClient.recent("buyer-1", "veh-1", 30)).thenReturn(List.of(
                new OrderSummaryDto("100", recentlyOrderedPart.getId(), "veh-1", "PAID", LocalDateTime.now().minusDays(5)),
                // CANCELLED order must NOT trigger AVERTISSEMENT
                new OrderSummaryDto("101", okPart.getId(), "veh-1", "CANCELLED", LocalDateTime.now().minusDays(2))
        ));

        CartCheckRequest req = new CartCheckRequest("buyer-1", "veh-1", List.of(
                new CartCheckRequest.Item(okPart.getId(), 1),
                new CartCheckRequest.Item(okPart.getId(), 1), // merged -> quantite 2
                new CartCheckRequest.Item(dupCategory.getId(), 1),
                new CartCheckRequest.Item(selfBuy.getId(), 1),
                new CartCheckRequest.Item(incompatible.getId(), 1),
                new CartCheckRequest.Item(lowStock.getId(), 3),
                new CartCheckRequest.Item(hidden.getId(), 1),
                new CartCheckRequest.Item(recentlyOrderedPart.getId(), 1),
                new CartCheckRequest.Item(999999L, 1)
        ));

        mockMvc.perform(post("/api/listings/cart-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commandePossible").value(false))
                .andExpect(jsonPath("$.total").value(180.00)) // 2*80 + 1*20
                .andExpect(jsonPath("$.avertissements[0]", containsString("n'appartient pas")))
                .andExpect(jsonPath("$.lignes[0].quantite").value(2))
                .andExpect(jsonPath("$.lignes[0].verdict").value("OK"))
                .andExpect(jsonPath("$.lignes[1].verdict").value("DOUBLON_CATEGORIE"))
                .andExpect(jsonPath("$.lignes[2].verdict").value("AUTO_ACHAT"))
                .andExpect(jsonPath("$.lignes[3].verdict").value("INCOMPATIBLE"))
                .andExpect(jsonPath("$.lignes[4].verdict").value("STOCK_INSUFFISANT"))
                .andExpect(jsonPath("$.lignes[5].verdict").value("INDISPONIBLE"))
                .andExpect(jsonPath("$.lignes[6].verdict").value("AVERTISSEMENT"))
                .andExpect(jsonPath("$.lignes[7].verdict").value("INTROUVABLE"));

        // Degraded mode: Order service down -> still succeeds with warning
        when(orderClient.recent("buyer-1", "veh-1", 30)).thenThrow(new RuntimeException("Order timeout"));
        CartCheckRequest simpleReq = new CartCheckRequest("buyer-1", "veh-1",
                List.of(new CartCheckRequest.Item(okPart.getId(), 1)));

        mockMvc.perform(post("/api/listings/cart-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(simpleReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commandePossible").value(true))
                .andExpect(jsonPath("$.avertissements[1]", containsString("Historique de commandes indisponible")));
    }

    // =========================================================================
    // S4 : Score de confiance (Listings -> Order + Payment, User factice)
    // =========================================================================

    @Test
    void s4_trustScore_computesFiableAndDegradedModes() throws Exception {
        // 3 comparable listings -> median = 100.00
        annonceRepo.save(buildAnnonce("s-ref1", "Ref 1", "alternateur", Etat.NEUF, TypePiece.OEM, new BigDecimal("90.00"), 5, "Tunis"));
        annonceRepo.save(buildAnnonce("s-ref2", "Ref 2", "alternateur", Etat.NEUF, TypePiece.OEM, new BigDecimal("100.00"), 5, "Tunis"));
        annonceRepo.save(buildAnnonce("s-ref3", "Ref 3", "alternateur", Etat.NEUF, TypePiece.OEM, new BigDecimal("110.00"), 5, "Tunis"));

        Annonce target = annonceRepo.save(buildAnnonce("seller-top", "Alternateur Bosch", "alternateur",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("105.00"), 5, "Tunis"));

        when(orderClient.sellerStats("seller-top"))
                .thenReturn(new SellerOrderStatsDto(60, 1)); // cancellation ~1.6% <= 5%
        when(paymentClient.sellerStats("seller-top"))
                .thenReturn(new SellerPaymentStatsDto(25, 0, true));

        // Score capped at 100 (50 + 15 verified + 10 >=12m + 15 >=50 sales + 5 <=5% cancel + 5 payout + 5 0 disputes + 5 price)
        mockMvc.perform(get("/api/listings/{id}/trust", target.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.badge").value("FIABLE"))
                .andExpect(jsonPath("$.prixPosition").value("DANS_LA_MOYENNE"))
                .andExpect(jsonPath("$.degrade").value(false));

        // Degraded mode when Order and Payment are down
        when(orderClient.sellerStats("seller-top")).thenThrow(new RuntimeException("Order down"));
        when(paymentClient.sellerStats("seller-top")).thenThrow(new RuntimeException("Payment down"));
        mockMvc.perform(get("/api/listings/{id}/trust", target.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.degrade").value(true))
                .andExpect(jsonPath("$.sourcesIndisponibles[0]").value("order"))
                .andExpect(jsonPath("$.sourcesIndisponibles[1]").value("payment"));
    }

    // =========================================================================
    // A1 : Evenements OrderPaid & OrderCancelled (idempotents + JSON Order)
    // =========================================================================

    @Test
    void a1_orderPaidAndOrderCancelled_confirmReleaseAndAreIdempotent() throws Exception {
        Annonce a = annonceRepo.save(buildAnnonce("seller-1", "Kit embrayage", "embrayage",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("350.00"), 10, "Tunis"));

        // Reserve for order 42 (paid) and order 43 (cancelled)
        reservationService.reserve(a.getId(), new ReserveRequest("42", 2));
        reservationService.reserve(a.getId(), new ReserveRequest("43", 3));
        assertThat(annonceRepo.findById(a.getId()).orElseThrow().getStock()).isEqualTo(5);

        // Deserialize real JSON payload published by Order (numeric orderId + extra fields)
        String orderPaidJson = """
                {"orderId": 42, "buyerId": "11111111-1111-1111-1111-111111111111", "totalAmount": 700.00, "itemCount": 2}
                """;
        OrderPaidEvent paidEvent = objectMapper.readValue(orderPaidJson, OrderPaidEvent.class);
        assertThat(paidEvent.orderId()).isEqualTo("42");

        // Handle OrderPaid twice (idempotence)
        orderEventsListener.onOrderPaid(paidEvent);
        orderEventsListener.onOrderPaid(paidEvent);
        assertThat(reservationRepo.findByOrderId("42").orElseThrow().getStatut()).isEqualTo(StatutReservation.CONFIRMED);

        // Deserialize OrderCancelledEvent & handle twice (idempotence)
        String orderCancelledJson = """
                {"orderId": 43, "buyerId": "11111111-1111-1111-1111-111111111111", "reason": "Buyer request"}
                """;
        OrderCancelledEvent cancelledEvent = objectMapper.readValue(orderCancelledJson, OrderCancelledEvent.class);
        orderEventsListener.onOrderCancelled(cancelledEvent);
        orderEventsListener.onOrderCancelled(cancelledEvent);

        assertThat(reservationRepo.findByOrderId("43").orElseThrow().getStatut()).isEqualTo(StatutReservation.RELEASED);
        // Stock restored by 3 (5 -> 8)
        assertThat(annonceRepo.findById(a.getId()).orElseThrow().getStock()).isEqualTo(8);
    }

    // =========================================================================
    // A2 : Expiration automatique des reservations non payees
    // =========================================================================

    @Test
    void a2_expirationJob_releasesStaleReservationAndPublishesEvent() {
        Annonce a = annonceRepo.save(buildAnnonce("seller-1", "Radiateur", "refroidissement",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("220.00"), 10, "Tunis"));

        var stale = reservationService.reserve(a.getId(), new ReserveRequest("ORD-STALE", 4));
        var fresh = reservationService.reserve(a.getId(), new ReserveRequest("ORD-FRESH", 2));

        // Backdate stale reservation by 45 minutes (> 30m TTL)
        Instant oldTime = Instant.now().minus(45, ChronoUnit.MINUTES);
        jdbcTemplate.update("UPDATE reservation SET created_at = ? WHERE id = ?",
                Timestamp.from(oldTime), stale.id());

        reset(rabbitTemplate);
        expirationJob.expireStaleReservations();

        assertThat(reservationRepo.findById(stale.id()).orElseThrow().getStatut()).isEqualTo(StatutReservation.RELEASED);
        assertThat(reservationRepo.findById(fresh.id()).orElseThrow().getStatut()).isEqualTo(StatutReservation.RESERVED);
        // Stock was 10 - 4 - 2 = 4, stale returned 4 -> now 8
        assertThat(annonceRepo.findById(a.getId()).orElseThrow().getStock()).isEqualTo(8);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq(EXCHANGE), eq(ReservationExpiredEvent.KEY), captor.capture());
        ReservationExpiredEvent published = (ReservationExpiredEvent) captor.getValue();
        assertThat(published.orderId()).isEqualTo("ORD-STALE");
        assertThat(published.annonceId()).isEqualTo(a.getId());
        assertThat(published.quantite()).isEqualTo(4);
    }

    // =========================================================================
    // A3 : Alertes de stock (StockLow, OutOfStock, subscribe/unsubscribe, BackInStock)
    // =========================================================================

    @Test
    void a3_stockTransitionsAndBuyerAlerts_publishExpectedRabbitEvents() throws Exception {
        Annonce a = annonceRepo.save(buildAnnonce("seller-1", "Amortisseur", "suspension",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("150.00"), 5, "Tunis"));

        // 1) Stock drops from 5 -> 2 (<= threshold 3) -> StockLowEvent
        reservationService.reserve(a.getId(), new ReserveRequest("ORD-LOW", 3));
        ArgumentCaptor<Object> lowCaptor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq(EXCHANGE), eq(StockLowEvent.KEY), lowCaptor.capture());
        StockLowEvent lowEvent = (StockLowEvent) lowCaptor.getValue();
        assertThat(lowEvent.stock()).isEqualTo(2);
        assertThat(lowEvent.seuil()).isEqualTo(3);

        // Subscribe while still in stock -> 409 Conflict
        mockMvc.perform(post("/api/listings/{id}/stock-alerts", a.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockAlertRequest("buyer-1"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("ALREADY_IN_STOCK")));

        // 2) Stock drops from 2 -> 0 -> OutOfStockEvent + visible=false
        reset(rabbitTemplate);
        reservationService.reserve(a.getId(), new ReserveRequest("ORD-OUT", 2));
        assertThat(annonceRepo.findById(a.getId()).orElseThrow().isVisible()).isFalse();
        verify(rabbitTemplate).convertAndSend(eq(EXCHANGE), eq(OutOfStockEvent.KEY), any(OutOfStockEvent.class));

        // Unknown buyer -> 404
        mockMvc.perform(post("/api/listings/{id}/stock-alerts", a.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockAlertRequest("missing-buyer"))))
                .andExpect(status().isNotFound());

        // Subscribe buyer-1 and buyer-2, then unsubscribe buyer-2
        mockMvc.perform(post("/api/listings/{id}/stock-alerts", a.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockAlertRequest("buyer-1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.buyerId").value("buyer-1"));

        mockMvc.perform(post("/api/listings/{id}/stock-alerts", a.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockAlertRequest("buyer-2"))))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/listings/{id}/stock-alerts/{buyerId}", a.getId(), "buyer-2"))
                .andExpect(status().isNoContent());

        // 3) Seller restocks via PUT -> visible=true + BackInStockEvent with only buyer-1 + alerts purged
        reset(rabbitTemplate);
        Annonce restockBody = buildAnnonce("seller-1", "Amortisseur", "suspension",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("150.00"), 10, "Tunis");

        mockMvc.perform(put("/api/listings/{id}", a.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restockBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(true))
                .andExpect(jsonPath("$.stock").value(10));

        ArgumentCaptor<Object> backCaptor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, atLeastOnce()).convertAndSend(eq(EXCHANGE), eq(BackInStockEvent.KEY), backCaptor.capture());
        BackInStockEvent backEvent = (BackInStockEvent) backCaptor.getValue();
        assertThat(backEvent.buyerIds()).containsExactly("buyer-1");
        assertThat(stockAlertRepo.findBuyerIdsByAnnonceId(a.getId())).isEmpty();
    }

    @Test
    void buyerOrdersSummary_countsReservationsByStatus() throws Exception {
        Annonce a = annonceRepo.save(buildAnnonce("seller-1", "Bougie", "allumage",
                Etat.NEUF, TypePiece.OEM, new BigDecimal("35.00"), 10, "Tunis"));

        var resReserved = reservationService.reserve(a.getId(), new ReserveRequest("ORD-B1", 1));
        var resConfirmed = reservationService.reserve(a.getId(), new ReserveRequest("ORD-B2", 2));
        var resReleased = reservationService.reserve(a.getId(), new ReserveRequest("ORD-B3", 1));
        reservationService.confirm(resConfirmed.id());
        reservationService.release(resReleased.id());

        when(orderClient.byBuyer("buyer-1")).thenReturn(new OrderBuyerSummaryDto(4, List.of(
                new OrderSummaryDto(resReserved.orderId(), a.getId(), "veh-1", "PENDING", LocalDateTime.now()),
                new OrderSummaryDto(resConfirmed.orderId(), a.getId(), "veh-1", "PAID", LocalDateTime.now()),
                new OrderSummaryDto(resReleased.orderId(), a.getId(), "veh-1", "CANCELLED", LocalDateTime.now()),
                new OrderSummaryDto("ORD-NO-RES", a.getId(), "veh-1", "PAID", LocalDateTime.now())
        )));

        mockMvc.perform(get("/api/reservations/buyer/{buyerId}/summary", "buyer-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyerId").value("buyer-1"))
                .andExpect(jsonPath("$.totalOrders").value(4))
                .andExpect(jsonPath("$.reservedCount").value(1))
                .andExpect(jsonPath("$.confirmedCount").value(1))
                .andExpect(jsonPath("$.releasedCount").value(1))
                .andExpect(jsonPath("$.withoutReservationCount").value(1))
                .andExpect(jsonPath("$.details", hasSize(4)));

        // Unknown buyer -> 404
        mockMvc.perform(get("/api/reservations/buyer/{buyerId}/summary", "missing-buyer"))
                .andExpect(status().isNotFound());

        // Order service down -> 503
        when(orderClient.byBuyer("buyer-1")).thenThrow(new RuntimeException("Order down"));
        mockMvc.perform(get("/api/reservations/buyer/{buyerId}/summary", "buyer-1"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("ORDER_SERVICE_UNAVAILABLE")));
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private Annonce buildAnnonce(String sellerId, String titre, String categorie, Etat etat,
                                 TypePiece type, BigDecimal prix, int stock, String ville) {
        Annonce a = new Annonce();
        a.setSellerId(sellerId);
        a.setTitre(titre);
        a.setCategorie(categorie);
        a.setEtat(etat);
        a.setType(type);
        a.setPrix(prix);
        a.setStock(stock);
        a.setVille(ville);
        a.setVisible(stock > 0);
        return a;
    }

    private Annonce saveCompatibleAnnonce(String sellerId, String titre, String categorie, Etat etat,
                                          TypePiece type, BigDecimal prix, int stock, String ville,
                                          boolean visible, String marque, String modele, int anneeDebut, int anneeFin) {
        Annonce a = buildAnnonce(sellerId, titre, categorie, etat, type, prix, stock, ville);
        a.setVisible(visible);
        Compatibilite c = new Compatibilite();
        c.setMarque(marque);
        c.setModele(modele);
        c.setAnneeDebut(anneeDebut);
        c.setAnneeFin(anneeFin);
        c.setAnnonce(a);
        a.getCompatibilites().add(c);
        return annonceRepo.save(a);
    }

    private FeignException.NotFound feignNotFound(String url) {
        Request req = Request.create(Request.HttpMethod.GET, url, Map.of(), null, StandardCharsets.UTF_8, new RequestTemplate());
        return new FeignException.NotFound("Not Found", req, null, Map.of());
    }
}
