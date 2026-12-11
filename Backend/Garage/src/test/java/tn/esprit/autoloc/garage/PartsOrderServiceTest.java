package tn.esprit.autoloc.garage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.OrderClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.CreateOrderRequestDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.OrderDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.PartsOrder;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.PartsOrderRepository;
import tn.esprit.autoloc.garage.service.PartsOrderService;
import tn.esprit.autoloc.garage.web.dto.PartsOrderResult;

import java.math.BigDecimal;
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

class PartsOrderServiceTest {

    private GarageRepository garageRepository;
    private PartsOrderRepository partsOrderRepository;
    private VehicleClient vehicleClient;
    private OrderClient orderClient;
    private PartsOrderService service;

    private Garage garage;
    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        garageRepository = mock(GarageRepository.class);
        partsOrderRepository = mock(PartsOrderRepository.class);
        vehicleClient = mock(VehicleClient.class);
        orderClient = mock(OrderClient.class);
        service = new PartsOrderService(garageRepository, partsOrderRepository, vehicleClient, orderClient);

        garage = new Garage();
        garage.setId(UUID.randomUUID());
        garage.setNom("G");
        garage.setMarques(List.of("Toyota"));

        when(garageRepository.findById(garage.getId())).thenReturn(Optional.of(garage));
        when(vehicleClient.vehicle(1L)).thenReturn(new VehicleDto(1L, "V", "P", 18500, BigDecimal.TEN, "W", "AVAILABLE", "d", true, 1L));
        when(vehicleClient.model(1L)).thenReturn(new ModelDto(1L, "Corolla", "2022", "Hybrid", "Automatic", 1800, 1L));
        when(vehicleClient.brand(1L)).thenReturn(new BrandDto(1L, "Toyota", "Japan", "d"));
        when(partsOrderRepository.saveAndFlush(any())).thenAnswer(inv -> {
            PartsOrder p = inv.getArgument(0);
            var f = PartsOrder.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(p, 11L);
            return p;
        });
        when(partsOrderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderClient.create(any())).thenReturn(new OrderDto(500L, buyer, new BigDecimal("500.00"),
                "PENDING", "2026-12-10T18:21:58.8006257", List.of()));
    }

    @Test
    void createsOrderWithComputedTotalAndSnapshot() {
        PartsOrderResult result = service.orderPart(garage.getId(), 1L, buyer,
                801L, "  Amortisseur Monroe  ", seller, new BigDecimal("210.00"), 2);

        ArgumentCaptor<CreateOrderRequestDto> sent = ArgumentCaptor.forClass(CreateOrderRequestDto.class);
        verify(orderClient).create(sent.capture());
        assertThat(sent.getValue().buyerId()).isEqualTo(buyer);
        assertThat(sent.getValue().items()).hasSize(1);
        assertThat(sent.getValue().items().get(0).listingId()).isEqualTo(801L);
        assertThat(sent.getValue().items().get(0).titleSnapshot()).isEqualTo("Amortisseur Monroe");
        assertThat(sent.getValue().items().get(0).sellerId()).isEqualTo(seller);
        assertThat(sent.getValue().items().get(0).quantity()).isEqualTo(2);

        assertThat(result.orderId()).isEqualTo(500L);
        assertThat(result.totalAmount()).isEqualByComparingTo("420.00");
        assertThat(result.brand()).isEqualTo("Toyota");
        assertThat(result.status()).isEqualTo("CREATED");
    }

    @Test
    void unsupportedBrandDoesNotReachOrder() {
        garage.setMarques(List.of("Peugeot"));
        assertThatThrownBy(() -> service.orderPart(garage.getId(), 1L, buyer,
                801L, "x", seller, BigDecimal.TEN, 1))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("marque");
        verify(orderClient, never()).create(any());
    }

    @Test
    void vehicleDownDoesNotReachOrder() {
        when(vehicleClient.vehicle(1L)).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> service.orderPart(garage.getId(), 1L, buyer,
                801L, "x", seller, BigDecimal.TEN, 1))
                .isInstanceOf(ResponseStatusException.class);
        verify(orderClient, never()).create(any());
    }

    @Test
    void unknownVehicleIsNotFound() {
        when(vehicleClient.vehicle(1L)).thenThrow(feign(404, "{}"));
        assertThatThrownBy(() -> service.orderPart(garage.getId(), 1L, buyer,
                801L, "x", seller, BigDecimal.TEN, 1))
                .isInstanceOf(VehicleNotFoundException.class);
    }

    @Test
    void invalidQuantityIsRejected() {
        assertThatThrownBy(() -> service.orderPart(garage.getId(), 1L, buyer,
                801L, "x", seller, BigDecimal.TEN, 0))
                .isInstanceOf(ResponseStatusException.class);
        verify(orderClient, never()).create(any());
    }

    @Test
    void nonPositivePriceIsRejected() {
        assertThatThrownBy(() -> service.orderPart(garage.getId(), 1L, buyer,
                801L, "x", seller, BigDecimal.ZERO, 1))
                .isInstanceOf(ResponseStatusException.class);
        verify(orderClient, never()).create(any());
    }

    @Test
    void orderDownMarksFailed() {
        when(orderClient.create(any())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> service.orderPart(garage.getId(), 1L, buyer,
                801L, "x", seller, BigDecimal.TEN, 1))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Order");
        verify(partsOrderRepository, org.mockito.Mockito.atLeastOnce()).save(any());
    }

    private static feign.FeignException feign(int status, String body) {
        return feign.FeignException.errorStatus("VehicleClient#vehicle",
                feign.Response.builder().status(status).reason("status " + status)
                        .request(feign.Request.create(feign.Request.HttpMethod.GET, "http://vehicles/api/vehicles/1",
                                java.util.Map.of(), null, null, null))
                        .headers(java.util.Map.of())
                        .body(body, java.nio.charset.StandardCharsets.UTF_8).build());
    }
}
