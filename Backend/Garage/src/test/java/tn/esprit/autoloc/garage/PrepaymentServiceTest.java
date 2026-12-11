package tn.esprit.autoloc.garage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.PaymentClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.PaymentDto;
import tn.esprit.autoloc.garage.client.dto.PaymentRequestDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.Prepayment;
import tn.esprit.autoloc.garage.domain.ServiceOffer;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.PrepaymentRepository;
import tn.esprit.autoloc.garage.repository.ServiceOfferRepository;
import tn.esprit.autoloc.garage.service.PrepaymentService;
import tn.esprit.autoloc.garage.web.dto.PrepaymentResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PrepaymentServiceTest {

    private GarageRepository garageRepository;
    private ServiceOfferRepository offerRepository;
    private PrepaymentRepository prepaymentRepository;
    private VehicleClient vehicleClient;
    private PaymentClient paymentClient;
    private PrepaymentService service;

    private Garage garage;
    private ServiceOffer offer;
    private final UUID buyer = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        garageRepository = mock(GarageRepository.class);
        offerRepository = mock(ServiceOfferRepository.class);
        prepaymentRepository = mock(PrepaymentRepository.class);
        vehicleClient = mock(VehicleClient.class);
        paymentClient = mock(PaymentClient.class);
        service = new PrepaymentService(garageRepository, offerRepository, prepaymentRepository,
                vehicleClient, paymentClient,
                new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules());

        garage = new Garage();
        garage.setId(UUID.randomUUID());
        garage.setNom("G");
        garage.setMarques(List.of("Toyota"));
        offer = new ServiceOffer();
        offer.setId(UUID.randomUUID());
        offer.setGarage(garage);
        offer.setServiceTypeCode("VIDANGE");
        offer.setNom("Vidange");
        offer.setPrix(new BigDecimal("80.00"));
        offer.setDureeMin(45);
        offer.setActive(true);

        when(garageRepository.findById(garage.getId())).thenReturn(Optional.of(garage));
        when(offerRepository.findById(offer.getId())).thenReturn(Optional.of(offer));
        when(vehicleClient.vehicle(1L)).thenReturn(new VehicleDto(1L, "V", "P", 18500, BigDecimal.TEN, "W", "AVAILABLE", "d", true, 1L));
        when(vehicleClient.model(1L)).thenReturn(new ModelDto(1L, "Corolla", "2022", "Hybrid", "Automatic", 1800, 1L));
        when(vehicleClient.brand(1L)).thenReturn(new BrandDto(1L, "Toyota", "Japan", "d"));
        when(prepaymentRepository.findByGarageIdAndServiceIdAndVehicleId(any(), any(), any())).thenReturn(Optional.empty());
        when(prepaymentRepository.saveAndFlush(any())).thenAnswer(inv -> {
            Prepayment p = inv.getArgument(0);
            if (p.getId() == null) {
                var f = Prepayment.class.getDeclaredField("id");
                f.setAccessible(true);
                f.set(p, 42L);
            }
            return p;
        });
        when(prepaymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentClient.create(any())).thenAnswer(inv -> {
            PaymentRequestDto r = inv.getArgument(0);
            return new PaymentDto(7L, r.orderId(), r.buyerId(), r.amount(), r.currency(), r.method(),
                    "SUCCESS", null, r.idempotencyKey(), Instant.now());
        });
    }

    @Test
    void chargeUsesStoredPriceNotClientInput() {
        PrepaymentResult result = service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CARD", false);

        ArgumentCaptor<PaymentRequestDto> sent = ArgumentCaptor.forClass(PaymentRequestDto.class);
        verify(paymentClient).create(sent.capture());
        assertThat(sent.getValue().amount()).isEqualByComparingTo("80.00");
        assertThat(sent.getValue().currency()).isEqualTo("TND");
        assertThat(sent.getValue().method()).isEqualTo("CARD");
        assertThat(sent.getValue().orderId()).isEqualTo(42L);
        assertThat(sent.getValue().idempotencyKey()).isEqualTo("garage-prepay:42");
        assertThat(result.status()).isEqualTo("SUCCEEDED");
        assertThat(result.paymentId()).isEqualTo(7L);
        assertThat(result.brand()).isEqualTo("Toyota");
    }

    @Test
    void unsupportedBrandIsRejectedBeforeCharging() {
        garage.setMarques(List.of("Peugeot"));

        assertThatThrownBy(() -> service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CASH", false))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("marque");
        verify(paymentClient, never()).create(any());
    }

    @Test
    void inactiveServiceIsRejected() {
        offer.setActive(false);
        assertThatThrownBy(() -> service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CASH", false))
                .isInstanceOf(ResponseStatusException.class);
        verify(paymentClient, never()).create(any());
    }

    @Test
    void invalidMethodIsRejected() {
        assertThatThrownBy(() -> service.prepay(garage.getId(), offer.getId(), 1L, buyer, "BITCOIN", false))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void vehicleDownDoesNotCharge() {
        when(vehicleClient.vehicle(1L)).thenThrow(new RuntimeException("down"));

        assertThatThrownBy(() -> service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CASH", false))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Vehicle");
        verify(paymentClient, never()).create(any());
    }

    @Test
    void unknownVehicleIsNotFound() {
        when(vehicleClient.vehicle(1L)).thenThrow(feignNotFound());
        assertThatThrownBy(() -> service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CASH", false))
                .isInstanceOf(VehicleNotFoundException.class);
    }

    @Test
    void paymentDeclinedMarksFailedAndDoesNotThrowSuccess() {
        org.mockito.Mockito.doAnswer(inv -> {
            PaymentRequestDto r = inv.getArgument(0);
            return new PaymentDto(8L, r.orderId(), r.buyerId(), r.amount(), r.currency(), r.method(),
                    "FAILED", "Carte refusée", r.idempotencyKey(), Instant.now());
        }).when(paymentClient).create(any());

        PrepaymentResult result = service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CARD", true);
        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(result.failureReason()).isEqualTo("Carte refusée");
    }

    @Test
    void paymentRequired402IsRecordedAsDeclinedNotOutage() {
        org.mockito.Mockito.doThrow(feignStatus(402,
                "{\"id\":3,\"orderId\":42,\"status\":\"FAILED\",\"failureReason\":\"Echec simule du paiement\"}")
        ).when(paymentClient).create(any());

        PrepaymentResult result = service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CARD", true);

        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(result.failureReason()).isEqualTo("Echec simule du paiement");
    }

    @Test
    void settledPrepaymentIsReplayedWithoutSecondCharge() {
        Prepayment settled = new Prepayment();
        settled.setGarageId(garage.getId());
        settled.setServiceId(offer.getId());
        settled.setVehicleId(1L);
        settled.setBuyerId(buyer);
        settled.setAmount(new BigDecimal("80.00"));
        settled.setMethod("CARD");
        settled.setStatus(Prepayment.Status.SUCCEEDED);
        settled.setPaymentId(7L);
        when(prepaymentRepository.findByGarageIdAndServiceIdAndVehicleId(any(), any(), any()))
                .thenReturn(Optional.of(settled));

        PrepaymentResult result = service.prepay(garage.getId(), offer.getId(), 1L, buyer, "CARD", false);

        assertThat(result.replayed()).isTrue();
        assertThat(result.paymentId()).isEqualTo(7L);
        verify(paymentClient, never()).create(any());
    }

    private static feign.FeignException feignStatus(int status, String body) {
        return feign.FeignException.errorStatus("PaymentClient#create",
                feign.Response.builder().status(status).reason("status " + status)
                        .request(feign.Request.create(feign.Request.HttpMethod.POST, "http://payment/api/payments",
                                java.util.Map.of(), null, null, null))
                        .headers(java.util.Map.of())
                        .body(body, java.nio.charset.StandardCharsets.UTF_8)
                        .build());
    }

    private static feign.FeignException feignNotFound() {
        return feign.FeignException.errorStatus("VehicleClient#vehicle",
                feign.Response.builder().status(404).reason("Not Found")
                        .request(feign.Request.create(feign.Request.HttpMethod.GET, "http://vehicles/api/vehicles/1",
                                java.util.Map.of(), null, null, null))
                        .headers(java.util.Map.of()).build());
    }
}
