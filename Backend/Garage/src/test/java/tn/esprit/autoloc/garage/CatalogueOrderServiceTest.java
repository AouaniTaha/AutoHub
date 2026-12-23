package tn.esprit.autoloc.garage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.ListingsClient;
import tn.esprit.autoloc.garage.client.OrderClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.CheckoutOrderRequestDto;
import tn.esprit.autoloc.garage.client.dto.CheckoutOrderResponseDto;
import tn.esprit.autoloc.garage.client.dto.PaymentDto;
import tn.esprit.autoloc.garage.client.dto.ListingDto;
import tn.esprit.autoloc.garage.client.dto.ListingPageDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.OrderDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.PartsOrderRepository;
import tn.esprit.autoloc.garage.service.CatalogueOrderService;
import tn.esprit.autoloc.garage.web.dto.PartsOrderResult;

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

class CatalogueOrderServiceTest {

    private GarageRepository garageRepository;
    private PartsOrderRepository partsOrderRepository;
    private VehicleClient vehicleClient;
    private ListingsClient listingsClient;
    private OrderClient orderClient;
    private CatalogueOrderService service;

    private Garage garage;
    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();

    private ListingDto listing;

    @BeforeEach
    void setUp() {
        garageRepository = mock(GarageRepository.class);
        partsOrderRepository = mock(PartsOrderRepository.class);
        vehicleClient = mock(VehicleClient.class);
        listingsClient = mock(ListingsClient.class);
        orderClient = mock(OrderClient.class);
        service = new CatalogueOrderService(garageRepository, partsOrderRepository,
                vehicleClient, listingsClient, orderClient);

        garage = new Garage();
        garage.setId(UUID.randomUUID());
        garage.setNom("G");
        garage.setMarques(List.of("Peugeot"));

        listing = new ListingDto(2L, "user-1", "Plaquettes de frein Peugeot 208", "Freinage",
                "NEUF", "OEM", new BigDecimal("80.00"), 5, 0, "Tunis", true,
                List.of(new ListingDto.CompatibilityDto(1L, "Peugeot", "208", 2015, 2020)));

        // Vehicle 1 is a Toyota Corolla 2022 in the real dataset; use a Peugeot 208 2018 here.
        when(garageRepository.findById(garage.getId())).thenReturn(Optional.of(garage));
        when(vehicleClient.vehicle(1L)).thenReturn(new VehicleDto(1L, "V", "P", 18500, BigDecimal.TEN, "W", "AVAILABLE", "d", true, 1L));
        when(vehicleClient.model(1L)).thenReturn(new ModelDto(1L, "208", "2018", "Petrol", "Manual", 1200, 1L));
        when(vehicleClient.brand(1L)).thenReturn(new BrandDto(1L, "Peugeot", "France", "d"));
        when(listingsClient.byId(2L)).thenReturn(listing);
        when(partsOrderRepository.saveAndFlush(any())).thenAnswer(inv -> {
            tn.esprit.autoloc.garage.domain.PartsOrder p = inv.getArgument(0);
            var f = tn.esprit.autoloc.garage.domain.PartsOrder.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(p, 5L);
            return p;
        });
        when(partsOrderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderClient.checkout(any())).thenReturn(new CheckoutOrderResponseDto(
                new OrderDto(900L, buyer, new BigDecimal("160.00"), "PAID", "2026-12-10T18:00:00", List.of()),
                new PaymentDto(77L, 900L, buyer, new BigDecimal("160.00"), "TND", "CARD",
                        "SUCCESS", null, "ORDER-900", Instant.now()),
                List.of("RES-900-2"),
                "COMPLETED"));
    }

    @Test
    void ordersListingDiscoveredFromCatalogue() {
        PartsOrderResult result = service.orderFromCatalogue(garage.getId(), 1L, buyer, 2L, 2, seller);

        ArgumentCaptor<CheckoutOrderRequestDto> sent = ArgumentCaptor.forClass(CheckoutOrderRequestDto.class);
        verify(orderClient).checkout(sent.capture());
        assertThat(sent.getValue().buyerId()).isEqualTo(buyer);
        assertThat(sent.getValue().paymentMethod()).isEqualTo("CARD");
        assertThat(sent.getValue().items()).hasSize(1);
        assertThat(sent.getValue().items().get(0).listingId()).isEqualTo(2L);
        assertThat(sent.getValue().items().get(0).quantity()).isEqualTo(2);
        assertThat(result.orderId()).isEqualTo(900L);
        assertThat(result.status()).isEqualTo("CREATED");
        assertThat(result.orderStatus()).isEqualTo("PAID");
        assertThat(result.totalAmount()).isEqualByComparingTo("160.00");
    }

    @Test
    void nonUuidSellerFromListingsRequiresOverride() {
        assertThatThrownBy(() -> service.orderFromCatalogue(garage.getId(), 1L, buyer, 2L, 1, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("sellerId");
        verify(orderClient, never()).checkout(any());
    }

    @Test
    void listingThatDoesNotFitTheModelYearIsRejected() {
        // Vehicle model year 2018 fits 2015-2020; shift the window so it no longer does.
        when(listingsClient.byId(2L)).thenReturn(new ListingDto(2L, "user-1", "Plaquettes", "Freinage",
                "NEUF", "OEM", new BigDecimal("80.00"), 5, 0, "Tunis", true,
                List.of(new ListingDto.CompatibilityDto(1L, "Peugeot", "208", 2021, 2024))));

        assertThatThrownBy(() -> service.orderFromCatalogue(garage.getId(), 1L, buyer, 2L, 1, seller))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("correspond");
        verify(orderClient, never()).checkout(any());
    }

    @Test
    void insufficientStockIsRejected() {
        assertThatThrownBy(() -> service.orderFromCatalogue(garage.getId(), 1L, buyer, 2L, 6, seller))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Stock");
        verify(orderClient, never()).checkout(any());
    }

    @Test
    void reservedStockCountsAgainstAvailability() {
        when(listingsClient.byId(2L)).thenReturn(new ListingDto(2L, "user-1", "T", "Freinage",
                "NEUF", "OEM", new BigDecimal("80.00"), 5, 4, "Tunis", true,
                List.of(new ListingDto.CompatibilityDto(1L, "Peugeot", "208", 2015, 2020))));

        assertThatThrownBy(() -> service.orderFromCatalogue(garage.getId(), 1L, buyer, 2L, 2, seller))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Stock");
    }

    @Test
    void invisibleListingIsRejected() {
        when(listingsClient.byId(2L)).thenReturn(new ListingDto(2L, "user-1", "T", "Freinage",
                "NEUF", "OEM", new BigDecimal("80.00"), 5, 0, "Tunis", false,
                List.of(new ListingDto.CompatibilityDto(1L, "Peugeot", "208", 2015, 2020))));

        assertThatThrownBy(() -> service.orderFromCatalogue(garage.getId(), 1L, buyer, 2L, 1, seller))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("visible");
    }

    @Test
    void brandNotServedIsRejected() {
        garage.setMarques(List.of("Toyota"));
        assertThatThrownBy(() -> service.orderFromCatalogue(garage.getId(), 1L, buyer, 2L, 1, seller))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("marque");
    }

    @Test
    void catalogueFiltersByFitAndStockLocally() {
        ListingDto wrongYear = new ListingDto(3L, "user-1", "Autre", "Freinage", "NEUF", "OEM",
                new BigDecimal("50.00"), 5, 0, "Tunis", true,
                List.of(new ListingDto.CompatibilityDto(2L, "Peugeot", "208", 2021, 2024)));
        ListingDto outOfStock = new ListingDto(4L, "user-1", "Vide", "Freinage", "NEUF", "OEM",
                new BigDecimal("50.00"), 1, 1, "Tunis", true,
                List.of(new ListingDto.CompatibilityDto(3L, "Peugeot", "208", 2015, 2020)));
        when(listingsClient.search(any(), any(), any(Integer.class), any(Integer.class)))
                .thenReturn(new ListingPageDto(List.of(listing, wrongYear, outOfStock), 3, 0, 100));

        List<ListingDto> result = service.catalogueFor(garage.getId(), 1L, null);

        assertThat(result).extracting(ListingDto::id).containsExactly(2L);
    }
}
