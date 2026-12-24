package tn.esprit.autoloc.garage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.AppointmentClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.AppointmentDto;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.CreateAppointmentDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.ExternalRef;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.Mechanic;
import tn.esprit.autoloc.garage.domain.Qualification;
import tn.esprit.autoloc.garage.domain.ServiceOffer;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.ServiceOfferRepository;
import tn.esprit.autoloc.garage.service.BookingService;
import tn.esprit.autoloc.garage.service.ExternalRefService;
import tn.esprit.autoloc.garage.web.dto.BookingResult;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingServiceTest {

    private GarageRepository garageRepository;
    private ServiceOfferRepository offerRepository;
    private VehicleClient vehicleClient;
    private AppointmentClient appointmentClient;
    private ExternalRefService externalRefs;
    private BookingService service;

    private Garage garage;
    private ServiceOffer offer;
    private Mechanic qualified;
    private Mechanic unqualified;
    private final UUID customer = UUID.randomUUID();
    private final OffsetDateTime start = OffsetDateTime.parse("2026-04-01T09:00:00Z");

    @BeforeEach
    void setUp() {
        garageRepository = mock(GarageRepository.class);
        offerRepository = mock(ServiceOfferRepository.class);
        vehicleClient = mock(VehicleClient.class);
        appointmentClient = mock(AppointmentClient.class);
        externalRefs = mock(ExternalRefService.class);
        service = new BookingService(garageRepository, offerRepository, vehicleClient,
                appointmentClient, externalRefs);

        garage = new Garage();
        garage.setId(UUID.randomUUID());
        garage.setNom("G");
        garage.setOwnerId(UUID.randomUUID());
        garage.setMarques(List.of("Toyota"));

        offer = new ServiceOffer();
        offer.setId(UUID.randomUUID());
        offer.setGarage(garage);
        offer.setNom("Vidange");
        offer.setServiceTypeCode("VIDANGE");
        offer.setPrix(new BigDecimal("80.00"));
        offer.setDureeMin(45);
        offer.setActive(true);

        qualified = mechanic("Ali", true, "VIDANGE");
        unqualified = mechanic("Bob", true, "FREINAGE");
        garage.setMechanics(List.of(unqualified, qualified));

        when(garageRepository.findById(garage.getId())).thenReturn(Optional.of(garage));
        when(offerRepository.findById(offer.getId())).thenReturn(Optional.of(offer));
        when(vehicleClient.vehicle(1L)).thenReturn(new VehicleDto(1L, "V", "P", 18500, BigDecimal.TEN, "W", "AVAILABLE", "d", true, 1L));
        when(vehicleClient.model(1L)).thenReturn(new ModelDto(1L, "Corolla", "2022", "Hybrid", "Automatic", 1800, 1L));
        when(vehicleClient.brand(1L)).thenReturn(new BrandDto(1L, "Toyota", "Japan", "d"));
        when(externalRefs.remoteId(ExternalRef.Kind.GARAGE, garage.getId())).thenReturn(10L);
        when(externalRefs.remoteId(ExternalRef.Kind.SERVICE, offer.getId())).thenReturn(7L);
        when(externalRefs.remoteId(ExternalRef.Kind.MECHANIC, qualified.getId())).thenReturn(3L);
        when(appointmentClient.create(any())).thenAnswer(inv -> {
            CreateAppointmentDto r = inv.getArgument(0);
            return new AppointmentDto(UUID.randomUUID(), r.customerId(), r.vehicleId(), r.garageId(),
                    r.garageOwnerId(), r.serviceId(), r.serviceName(), r.price(), r.mechanicId(),
                    null, r.startAt(), r.endAt(), "PENDING", true, null);
        });
    }

    @Test
    void booksWithMappedIdsSnapshotAndComputedEnd() {
        BookingResult result = service.book(garage.getId(), offer.getId(), 1L, customer, null, start);

        ArgumentCaptor<CreateAppointmentDto> sent = ArgumentCaptor.forClass(CreateAppointmentDto.class);
        verify(appointmentClient).create(sent.capture());
        CreateAppointmentDto dto = sent.getValue();
        assertThat(dto.garageId()).isEqualTo(10L);
        assertThat(dto.serviceId()).isEqualTo(7L);
        assertThat(dto.mechanicId()).isEqualTo(3L);
        assertThat(dto.price()).isEqualByComparingTo("80.00");
        assertThat(dto.vehicleSnapshot().brand()).isEqualTo("Toyota");
        assertThat(dto.vehicleSnapshot().model()).isEqualTo("Corolla");
        assertThat(dto.vehicleSnapshot().vehicleYear()).isEqualTo(2022);
        assertThat(dto.endAt()).isEqualTo("2026-04-01T09:45Z");
        assertThat(result.status()).isEqualTo("PENDING");
        assertThat(result.mechanicId()).isEqualTo(qualified.getId().toString());
    }

    @Test
    void picksFirstQualifiedMechanicWhenNoneRequested() {
        service.book(garage.getId(), offer.getId(), 1L, customer, null, start);
        ArgumentCaptor<CreateAppointmentDto> sent = ArgumentCaptor.forClass(CreateAppointmentDto.class);
        verify(appointmentClient).create(sent.capture());
        assertThat(sent.getValue().mechanicId()).isEqualTo(3L);
    }

    @Test
    void requestedUnqualifiedMechanicIsRejectedWithoutCallingAppointment() {
        assertThatThrownBy(() -> service.book(garage.getId(), offer.getId(), 1L, customer,
                unqualified.getId(), start))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("qualifié");
        verify(appointmentClient, never()).create(any());
    }

    @Test
    void noQualifiedMechanicIsRejected() {
        garage.setMechanics(List.of(unqualified));
        assertThatThrownBy(() -> service.book(garage.getId(), offer.getId(), 1L, customer, null, start))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("qualifié");
        verify(appointmentClient, never()).create(any());
    }

    @Test
    void unsupportedBrandIsRejected() {
        garage.setMarques(List.of("Peugeot"));
        assertThatThrownBy(() -> service.book(garage.getId(), offer.getId(), 1L, customer, null, start))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("marque");
        verify(appointmentClient, never()).create(any());
    }

    @Test
    void vehicleDownDoesNotBook() {
        when(vehicleClient.vehicle(1L)).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> service.book(garage.getId(), offer.getId(), 1L, customer, null, start))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Vehicle");
        verify(appointmentClient, never()).create(any());
    }

    @Test
    void unknownVehicleIsNotFound() {
        when(vehicleClient.vehicle(1L)).thenThrow(feign(404));
        assertThatThrownBy(() -> service.book(garage.getId(), offer.getId(), 1L, customer, null, start))
                .isInstanceOf(VehicleNotFoundException.class);
    }

    @Test
    void appointmentUnavailableIsReportedAsServiceUnavailable() {
        org.mockito.Mockito.doThrow(new RuntimeException("down")).when(appointmentClient).create(any());
        assertThatThrownBy(() -> service.book(garage.getId(), offer.getId(), 1L, customer, null, start))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Appointment");
    }

    @Test
    void appointmentConflictIsReportedAsConflict() {
        org.mockito.Mockito.doThrow(feign(409)).when(appointmentClient).create(any());
        assertThatThrownBy(() -> service.book(garage.getId(), offer.getId(), 1L, customer, null, start))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("créneau");
    }

    private Mechanic mechanic(String nom, boolean disponible, String code) {
        Mechanic m = new Mechanic();
        m.setId(UUID.randomUUID());
        m.setNom(nom);
        m.setDisponible(disponible);
        Qualification q = new Qualification();
        q.setServiceTypeCode(code);
        m.setQualifications(List.of(q));
        return m;
    }

    private static feign.FeignException feign(int status) {
        return feign.FeignException.errorStatus("call",
                feign.Response.builder().status(status).reason("status " + status)
                        .request(feign.Request.create(feign.Request.HttpMethod.POST, "http://svc/api/x",
                                java.util.Map.of(), null, null, null))
                        .headers(java.util.Map.of()).build());
    }
}
