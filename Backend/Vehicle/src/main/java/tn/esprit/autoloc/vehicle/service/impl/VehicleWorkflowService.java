package tn.esprit.autoloc.vehicle.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tn.esprit.autoloc.vehicle.dto.InspectionBookingDto;
import tn.esprit.autoloc.vehicle.dto.ReservationSummaryDto;
import tn.esprit.autoloc.vehicle.dto.ReserveVehicleRequest;
import tn.esprit.autoloc.vehicle.dto.VehicleDto;
import tn.esprit.autoloc.vehicle.entity.Vehicle;
import tn.esprit.autoloc.vehicle.entity.VehicleStatus;
import tn.esprit.autoloc.vehicle.event.VehicleReservationExpiredEvent;
import tn.esprit.autoloc.vehicle.event.VehicleReservationExpiredMessage;
import tn.esprit.autoloc.vehicle.event.VehicleStatusChangedEvent;
import tn.esprit.autoloc.vehicle.event.VehicleStatusChangedMessage;
import tn.esprit.autoloc.vehicle.exception.BusinessRuleViolationException;
import tn.esprit.autoloc.vehicle.exception.ResourceNotFoundException;
import tn.esprit.autoloc.vehicle.exception.SagaCompensationException;
import tn.esprit.autoloc.vehicle.integration.*;
import tn.esprit.autoloc.vehicle.mapper.VehicleMapper;
import tn.esprit.autoloc.vehicle.repository.VehicleRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VehicleWorkflowService {

    private final VehicleRepository vehicleRepository;
    private final VehicleMapper vehicleMapper;
    private final UserClient userClient;
    private final ListingsClient listingsClient;
    private final OrderClient orderClient;
    private final PaymentClient paymentClient;
    private final GarageClient garageClient;
    private final AppointmentClient appointmentClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Value("${vehicle.publishing.max-per-owner:5}")
    private long maxPublishedPerOwner;

    @Value("${vehicle.reservation.duration:PT24H}")
    private Duration reservationDuration;

    @Transactional
    public VehicleDto publish(Long id) {
        Vehicle vehicle = findVehicle(id);
        if (vehicle.getVehicleStatus() != VehicleStatus.DRAFT) {
            throw new BusinessRuleViolationException("Only draft vehicles can be published");
        }
        if (vehicle.getOwnerId() == null) {
            throw new BusinessRuleViolationException("Vehicle must have an owner before publishing");
        }
        if (!StringUtils.hasText(vehicle.getVin()) || vehicle.getMileage() == null
                || vehicle.getMileage() < 0 || vehicle.getPrice() == null
                || vehicle.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleViolationException("Vehicle must have a VIN, mileage and positive price");
        }
        if (vehicleRepository.findByVin(vehicle.getVin())
                .filter(existing -> !existing.getId().equals(vehicle.getId())).isPresent()) {
            throw new BusinessRuleViolationException("Vehicle VIN must be unique");
        }

        RemoteUserDto owner = userClient.getUser(vehicle.getOwnerId());
        if (owner == null || !StringUtils.hasText(owner.email()) || !StringUtils.hasText(owner.phone())) {
            throw new BusinessRuleViolationException("Owner profile must include an email and phone number");
        }
        if (vehicleRepository.countByOwnerIdAndVehicleStatus(vehicle.getOwnerId(), VehicleStatus.PUBLISHED)
                >= maxPublishedPerOwner) {
            throw new BusinessRuleViolationException(
                    "Owner has reached the maximum of " + maxPublishedPerOwner + " published vehicles");
        }

        if (StringUtils.hasText(owner.uuid()) && vehicle.getOwnerUuid() == null) {
            vehicle.setOwnerUuid(owner.uuid());
        }

        transition(vehicle, VehicleStatus.PUBLISHED);
        return vehicleMapper.toDto(vehicleRepository.saveAndFlush(vehicle));
    }

    @Transactional
    public VehicleDto withdraw(Long id) {
        Vehicle vehicle = findVehicle(id);
        if (vehicle.getVehicleStatus() != VehicleStatus.DRAFT
                && vehicle.getVehicleStatus() != VehicleStatus.PUBLISHED) {
            throw new BusinessRuleViolationException("Only draft or published vehicles can be withdrawn");
        }
        transition(vehicle, VehicleStatus.WITHDRAWN);
        return vehicleMapper.toDto(vehicleRepository.saveAndFlush(vehicle));
    }

    @Transactional(readOnly = true)
    public List<CompatiblePartDto> compatibleParts(Long id, String etat, BigDecimal prixMax) {
        if (prixMax != null && prixMax.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("prixMax must not be negative");
        }
        Vehicle vehicle = findVehicle(id);
        String year = vehicle.getModel().getYear();
        if (year == null || !year.matches("\\d{4}")) {
            throw new IllegalArgumentException("Vehicle model must have a four-digit year to search compatible parts");
        }

        List<CompatiblePartDto> parts = listingsClient.findCompatibleParts(
                vehicle.getModel().getBrand().getName(), vehicle.getModel().getName(), Integer.valueOf(year));
        if (parts == null) {
            throw new IllegalStateException("Listings service returned an empty response");
        }
        Comparator<CompatiblePartDto> ranking = Comparator
                .comparing(CompatiblePartDto::prix, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(part -> conditionRank(part.etat()), Comparator.reverseOrder());
        return parts.stream()
                .filter(part -> etat == null || etat.equalsIgnoreCase(part.etat()))
                .filter(part -> prixMax == null || (part.prix() != null && part.prix().compareTo(prixMax) <= 0))
                .filter(part -> part.stock() == null
                        || part.stock() - (part.stockReserve() == null ? 0 : part.stockReserve()) > 0)
                .sorted(ranking)
                .toList();
    }

    @Transactional
    public ReservationSummaryDto reserve(Long id, ReserveVehicleRequest request) {
        Vehicle vehicle = findVehicle(id);
        if (vehicle.getVehicleStatus() != VehicleStatus.PUBLISHED || !Boolean.TRUE.equals(vehicle.getAvailable())) {
            throw new BusinessRuleViolationException("Vehicle is not available for reservation");
        }
        if (vehicle.getOwnerId() == null || vehicle.getOwnerId().equals(request.buyerId())) {
            throw new BusinessRuleViolationException("A vehicle owner cannot reserve their own vehicle");
        }

        RemoteUserDto buyer = userClient.getUser(request.buyerId());
        if (buyer == null) {
            throw new ResourceNotFoundException("Buyer not found with id: " + request.buyerId());
        }
        String buyerUuid = buyer.uuid() != null ? buyer.uuid() : String.valueOf(request.buyerId());

        Long orderId = null;
        Long paymentId = null;
        boolean orderRequestStarted = false;
        boolean depositResponseReceived = false;
        try {
            orderRequestStarted = true;

            OrderItemRequest item = new OrderItemRequest(
                    vehicle.getId(),
                    vehicle.getModel().getBrand().getName() + " " + vehicle.getModel().getName(),
                    vehicle.getOwnerUuid() != null ? vehicle.getOwnerUuid() : String.valueOf(vehicle.getOwnerId()),
                    vehicle.getPrice(),
                    1,
                    null
            );

            RemoteOrderDto order = orderClient.createOrder(new CreateOrderRequest(buyerUuid, List.of(item)));
            if (order == null || order.id() == null) {
                throw new IllegalStateException("Order service did not return an order id");
            }
            orderId = order.id();

            String idempotencyKey = UUID.randomUUID().toString();
            RemotePaymentDto payment = paymentClient.createPayment(
                    new PaymentRequest(orderId, buyerUuid, request.depositAmount(), "TND",
                            "CARD", idempotencyKey, false, false));
            depositResponseReceived = true;
            if (payment == null || payment.id() == null) {
                throw new IllegalStateException("Payment service did not return a payment id");
            }
            paymentId = payment.id();

            vehicle.setReservedBy(request.buyerId());
            vehicle.setReservedByUuid(buyerUuid);
            vehicle.setReservationOrderId(orderId);
            vehicle.setReservationExpiresAt(LocalDateTime.now().plus(reservationDuration));
            transition(vehicle, VehicleStatus.RESERVED);
            vehicleRepository.saveAndFlush(vehicle);
        } catch (RuntimeException failure) {
            compensateReservation(orderId, paymentId, orderRequestStarted, depositResponseReceived, failure);
            throw failure;
        }

        return new ReservationSummaryDto(vehicle.getId(), orderId, paymentId, request.buyerId(),
                request.depositAmount(), vehicle.getReservationExpiresAt());
    }

    @Transactional
    public InspectionBookingDto bookInspection(Long id) {
        Vehicle vehicle = findVehicle(id);
        if (vehicle.getVehicleStatus() != VehicleStatus.PUBLISHED
                || !Boolean.TRUE.equals(vehicle.getAvailable())) {
            throw new BusinessRuleViolationException("Only an available published vehicle can be inspected");
        }
        if (vehicle.getOwnerId() == null) {
            throw new BusinessRuleViolationException("Vehicle has no owner contact to include in the booking");
        }

        RemoteUserDto owner = userClient.getUser(vehicle.getOwnerId());
        if (owner == null) {
            throw new ResourceNotFoundException("Owner not found with id: " + vehicle.getOwnerId());
        }

        RecommendationsResponse recommendations = garageClient.getRecommendations(vehicle.getId(), false);
        if (recommendations == null || recommendations.recommendations() == null
                || recommendations.recommendations().isEmpty()) {
            throw new BusinessRuleViolationException("No inspection recommendations available for this vehicle");
        }

        RecommendationsResponse.ServiceRecommendationDto recommendation = recommendations.recommendations().get(0);
        String garageId = recommendation.suggestedGarageId() != null
                ? String.valueOf(recommendation.suggestedGarageId()) : null;
        Long serviceId = recommendation.suggestedServiceId();

        String ownerUuid = owner.uuid() != null ? owner.uuid() : String.valueOf(owner.id());
        AppointmentRequest.VehicleSnapshot vehicleSnapshot = new AppointmentRequest.VehicleSnapshot(
                vehicle.getModel().getBrand().getName(),
                vehicle.getModel().getName(),
                Integer.valueOf(vehicle.getModel().getYear())
        );

        AppointmentRequest appointmentRequest = new AppointmentRequest(
                ownerUuid,
                vehicle.getId(),
                garageId,
                serviceId,
                recommendation.serviceName(),
                recommendation.price(),
                null,
                null,
                null,
                null,
                true,
                vehicleSnapshot
        );

        RemoteAppointmentDto appointment = appointmentClient.createAppointment(appointmentRequest);
        if (appointment == null || appointment.id() == null) {
            throw new IllegalStateException("Appointment service did not return an appointment id");
        }

        vehicle.setInspectionStatus("BOOKED");
        vehicle.setInspectionAppointmentId(null);
        try {
            vehicleRepository.saveAndFlush(vehicle);
        } catch (RuntimeException failure) {
            log.error("Appointment {} was created remotely but could not be recorded for vehicle {}",
                    appointment.id(), vehicle.getId(), failure);
            throw new SagaCompensationException(
                    "Inspection appointment was created remotely but could not be recorded locally; "
                            + "manual reconciliation is required", failure);
        }
        String ownerName = String.join(" ", List.of(owner.firstName() == null ? "" : owner.firstName(),
                owner.lastName() == null ? "" : owner.lastName())).trim();
        return new InspectionBookingDto(vehicle.getId(), null, garageId,
                recommendation.serviceName(), null, owner.id(), ownerName,
                owner.email(), owner.phone(), vehicle.getInspectionStatus());
    }

    @Transactional
    public void onPaymentCompleted(Long vehicleId, Long orderId, Long newOwnerId) {
        Vehicle vehicle = findVehicle(vehicleId);
        if (vehicle.getVehicleStatus() == VehicleStatus.SOLD) {
            return;
        }
        if (vehicle.getVehicleStatus() != VehicleStatus.RESERVED) {
            log.warn("Ignoring payment.completed for vehicle {} without an active reservation", vehicleId);
            return;
        }
        if (newOwnerId == null) {
            throw new IllegalArgumentException("payment.completed event is missing the new owner id");
        }
        if (orderId != null && !orderId.equals(vehicle.getReservationOrderId())) {
            log.warn("Ignoring payment.completed for vehicle {} and stale order {}", vehicleId, orderId);
            return;
        }
        Long sellerId = vehicle.getOwnerId();
        vehicle.setOwnerId(newOwnerId);
        vehicle.setOwnerUuid(String.valueOf(newOwnerId));
        vehicle.setSoldAt(LocalDateTime.now());
        clearReservation(vehicle);
        transition(vehicle, VehicleStatus.SOLD, sellerId);
        vehicleRepository.saveAndFlush(vehicle);
    }

    @Transactional
    public void releaseReservation(Long vehicleId, Long orderId) {
        Vehicle vehicle = findVehicle(vehicleId);
        if (vehicle.getVehicleStatus() != VehicleStatus.RESERVED) {
            return;
        }
        if (orderId != null && !orderId.equals(vehicle.getReservationOrderId())) {
            log.warn("Ignoring reservation release for vehicle {} and stale order {}", vehicleId, orderId);
            return;
        }
        clearReservation(vehicle);
        transition(vehicle, VehicleStatus.PUBLISHED);
        vehicleRepository.saveAndFlush(vehicle);
    }

    @Transactional
    public void expireReservations() {
        LocalDateTime now = LocalDateTime.now();
        List<Vehicle> expired = vehicleRepository.findByVehicleStatusAndReservationExpiresAtBefore(
                VehicleStatus.RESERVED, now);
        for (Vehicle vehicle : expired) {
            Long orderId = vehicle.getReservationOrderId();
            clearReservation(vehicle);
            transition(vehicle, VehicleStatus.PUBLISHED);
            vehicleRepository.save(vehicle);
            applicationEventPublisher.publishEvent(new VehicleReservationExpiredEvent(
                    new VehicleReservationExpiredMessage(UUID.randomUUID(), vehicle.getId(), orderId,
                            vehicle.getOwnerId(), Instant.now())));
        }
    }

    private Vehicle findVehicle(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
    }

    private void transition(Vehicle vehicle, VehicleStatus newStatus) {
        transition(vehicle, newStatus, vehicle.getOwnerId());
    }

    private void transition(Vehicle vehicle, VehicleStatus newStatus, Long eventOwnerId) {
        VehicleStatus previousStatus = vehicle.getVehicleStatus() == null
                ? VehicleStatus.DRAFT : vehicle.getVehicleStatus();
        if (previousStatus == newStatus) {
            return;
        }
        vehicle.setVehicleStatus(newStatus);
        vehicle.setStatus(newStatus.name());
        vehicle.setAvailable(newStatus == VehicleStatus.PUBLISHED);
        applicationEventPublisher.publishEvent(new VehicleStatusChangedEvent(
                new VehicleStatusChangedMessage(UUID.randomUUID(), vehicle.getId(), eventOwnerId,
                        previousStatus, newStatus, Instant.now())));
    }

    private void clearReservation(Vehicle vehicle) {
        vehicle.setReservedBy(null);
        vehicle.setReservedByUuid(null);
        vehicle.setReservationOrderId(null);
        vehicle.setReservationExpiresAt(null);
    }

    private void compensateReservation(Long orderId, Long paymentId, boolean orderRequestStarted,
                                       boolean depositResponseReceived, RuntimeException failure) {
        boolean compensationFailed = false;
        if (paymentId != null) {
            try {
                paymentClient.refund(paymentId);
            } catch (RuntimeException compensationFailure) {
                failure.addSuppressed(compensationFailure);
                compensationFailed = true;
                log.error("Failed to refund payment {} while compensating vehicle reservation", paymentId,
                        compensationFailure);
            }
        } else if (depositResponseReceived) {
            compensationFailed = true;
            log.error("Payment response had no id; reservation compensation needs manual reconciliation",
                    failure);
        }
        if (orderId == null && orderRequestStarted) {
            compensationFailed = true;
            log.error("Order creation request returned no id; reservation compensation needs manual reconciliation",
                    failure);
        }
        if (orderId != null) {
            try {
                orderClient.cancelOrder(orderId, new CancelOrderRequest("Vehicle reservation failed"));
            } catch (RuntimeException compensationFailure) {
                failure.addSuppressed(compensationFailure);
                compensationFailed = true;
                log.error("Failed to cancel order {} while compensating vehicle reservation", orderId,
                        compensationFailure);
            }
        }
        if (compensationFailed) {
            throw new SagaCompensationException(
                    "Reservation failed and remote compensation was incomplete; manual reconciliation is required",
                    failure);
        }
    }

    private int conditionRank(String etat) {
        if (etat == null) {
            return 0;
        }
        return switch (etat.toUpperCase()) {
            case "NEUF", "NEW" -> 5;
            case "TRES_BON", "VERY_GOOD" -> 4;
            case "BON", "GOOD" -> 3;
            case "CORRECT", "FAIR" -> 2;
            case "A_REPARER", "FOR_PARTS" -> 1;
            default -> 0;
        };
    }
}
