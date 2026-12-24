package tn.esprit.autoloc.vehicle;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import tn.esprit.autoloc.vehicle.dto.ReserveVehicleRequest;
import tn.esprit.autoloc.vehicle.entity.Vehicle;
import tn.esprit.autoloc.vehicle.entity.VehicleStatus;
import tn.esprit.autoloc.vehicle.integration.*;
import tn.esprit.autoloc.vehicle.mapper.VehicleMapper;
import tn.esprit.autoloc.vehicle.repository.VehicleRepository;
import tn.esprit.autoloc.vehicle.service.impl.VehicleWorkflowService;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VehicleWorkflowServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private VehicleMapper vehicleMapper;
    @Mock
    private UserClient userClient;
    @Mock
    private ListingsClient listingsClient;
    @Mock
    private OrderClient orderClient;
    @Mock
    private PaymentClient paymentClient;
    @Mock
    private GarageClient garageClient;
    @Mock
    private AppointmentClient appointmentClient;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private VehicleWorkflowService workflowService;

    @BeforeEach
    void setConfigValues() {
        ReflectionTestUtils.setField(workflowService, "maxPublishedPerOwner", 5L);
    }

    @Test
    void publishingChecksOwnerAndTransitionsToPublished() {
        Vehicle vehicle = vehicle(VehicleStatus.DRAFT);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(vehicleRepository.findByVin(vehicle.getVin())).thenReturn(Optional.of(vehicle));
        when(userClient.getUser(10L)).thenReturn(new RemoteUserDto(10L, "uuid-001", "Seller", "One",
                "seller@example.test", "555-0100", null));
        when(vehicleRepository.saveAndFlush(vehicle)).thenReturn(vehicle);

        workflowService.publish(1L);

        assertThat(vehicle.getVehicleStatus()).isEqualTo(VehicleStatus.PUBLISHED);
        assertThat(vehicle.getAvailable()).isTrue();
        verify(applicationEventPublisher).publishEvent(isA(
                tn.esprit.autoloc.vehicle.event.VehicleStatusChangedEvent.class));
    }

    @Test
    void reserveCancelsPendingOrderWhenDepositCreationFails() {
        Vehicle vehicle = vehicle(VehicleStatus.PUBLISHED);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(userClient.getUser(20L)).thenReturn(new RemoteUserDto(20L, "uuid-002", "Buyer", "One",
                "buyer@example.test", "555-0200", null));
        when(orderClient.createOrder(any())).thenReturn(new RemoteOrderDto(700L, "uuid-002", 500.0, "PENDING", null));
        when(paymentClient.createPayment(any())).thenThrow(new IllegalStateException("Payment unavailable"));

        assertThatThrownBy(() -> workflowService.reserve(1L,
                new ReserveVehicleRequest(20L, new BigDecimal("500.00"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Payment unavailable");

        verify(orderClient).cancelOrder(eq(700L), any(CancelOrderRequest.class));
        verify(paymentClient, never()).refund(any());
        assertThat(vehicle.getVehicleStatus()).isEqualTo(VehicleStatus.PUBLISHED);
    }

    @Test
    void duplicatePaymentCompletionDoesNotChangeSoldVehicle() {
        Vehicle vehicle = vehicle(VehicleStatus.SOLD);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));

        workflowService.onPaymentCompleted(1L, 700L, 20L);

        verify(vehicleRepository, never()).saveAndFlush(any());
        verifyNoInteractions(applicationEventPublisher);
    }

    private Vehicle vehicle(VehicleStatus status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);
        vehicle.setVin("VIN-001");
        vehicle.setMileage(12000);
        vehicle.setPrice(new BigDecimal("20000.00"));
        vehicle.setOwnerId(10L);
        vehicle.setVehicleStatus(status);
        vehicle.setAvailable(status == VehicleStatus.PUBLISHED);
        return vehicle;
    }
}
