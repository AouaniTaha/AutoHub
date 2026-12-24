package tn.esprit.autoloc.user.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.user.dto.SellerReputationDto;
import tn.esprit.autoloc.user.dto.UserDashboardDto;
import tn.esprit.autoloc.user.entity.User;
import tn.esprit.autoloc.user.event.UserReputationUpdatedEvent;
import tn.esprit.autoloc.user.event.UserSuspendedEvent;
import tn.esprit.autoloc.user.exception.ResourceNotFoundException;
import tn.esprit.autoloc.user.integration.ListingsClient;
import tn.esprit.autoloc.user.integration.OrderClient;
import tn.esprit.autoloc.user.integration.VehicleClient;
import tn.esprit.autoloc.user.repository.UserRepository;
import tn.esprit.autoloc.user.service.UserWorkflowService;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserWorkflowServiceImpl implements UserWorkflowService {

    private final UserRepository userRepository;
    private final VehicleClient vehicleClient;
    private final OrderClient orderClient;
    private final ListingsClient listingsClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Override
    @Transactional(readOnly = true)
    public UserDashboardDto getUserDashboard(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        List<VehicleClient.RemoteVehicleDto> vehicles = vehicleClient.getVehiclesByOwner(userId);
        List<OrderClient.RemoteOrderDto> orders = orderClient.getOrdersByBuyer(user.getUuid());
        List<ListingsClient.RemoteListingDto> listings = listingsClient.searchListings(null, null, null, null);

        List<UserDashboardDto.VehicleSummaryDto> vehicleSummaries = vehicles.stream()
                .map(v -> new UserDashboardDto.VehicleSummaryDto(
                        v.id(), v.vin(), null, null, v.vehicleStatus(), v.price()))
                .collect(Collectors.toList());

        List<UserDashboardDto.OrderSummaryDto> orderSummaries = orders.stream()
                .map(o -> new UserDashboardDto.OrderSummaryDto(
                        o.id(), o.status(), o.totalAmount(), o.createdAt(),
                        o.items() != null ? o.items().size() : 0))
                .collect(Collectors.toList());

        List<UserDashboardDto.ListingSummaryDto> listingSummaries = listings.stream()
                .filter(l -> user.getUuid() != null && user.getUuid().equals(l.vendeurUuid()))
                .map(l -> new UserDashboardDto.ListingSummaryDto(
                        l.id(), l.titre(), l.categorie(), l.prix(), l.etat()))
                .collect(Collectors.toList());

        return new UserDashboardDto(
                mapToDto(user),
                vehicleSummaries,
                orderSummaries,
                listingSummaries,
                vehicleSummaries.size(),
                orderSummaries.size(),
                listingSummaries.size()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public SellerReputationDto getSellerReputation(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        List<VehicleClient.RemoteVehicleDto> vehicles = vehicleClient.getVehiclesByOwner(userId);
        int vehiclesSold = (int) vehicles.stream()
                .filter(v -> "SOLD".equals(v.vehicleStatus()))
                .count();

        List<OrderClient.RemoteOrderDto> orders = orderClient.getOrdersByBuyer(user.getUuid());
        int completedOrders = (int) orders.stream()
                .filter(o -> "DELIVERED".equals(o.status()) || "PAID".equals(o.status()))
                .count();

        double averageOrderValue = orders.stream()
                .filter(o -> o.totalAmount() != null)
                .mapToDouble(OrderClient.RemoteOrderDto::totalAmount)
                .average()
                .orElse(0.0);

        String reputationLevel = SellerReputationDto.calculateReputationLevel(
                user.getSellerRating(), user.getTotalSales());

        return new SellerReputationDto(
                user.getId(),
                user.getUuid(),
                user.getFirstName(),
                user.getLastName(),
                user.getSellerRating(),
                user.getTotalSales(),
                vehiclesSold,
                completedOrders,
                averageOrderValue,
                reputationLevel
        );
    }

    @Override
    @Transactional
    public void suspendUser(Long userId, String reason) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        user.setSuspended(true);
        user.setActive(false);
        userRepository.save(user);

        applicationEventPublisher.publishEvent(new UserSuspendedEvent(
                UUID.randomUUID(), userId, user.getUuid(), reason, Instant.now()));
    }

    @Override
    @Transactional
    public void activateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        user.setSuspended(false);
        user.setActive(true);
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void incrementUserSales(String userUuid) {
        User user = userRepository.findByUuid(userUuid);
        if (user != null) {
            user.setTotalSales((user.getTotalSales() != null ? user.getTotalSales() : 0) + 1);
            userRepository.save(user);
        }
    }

    @Override
    @Transactional
    public void incrementUserSales(Long userId) {
        userRepository.findById(userId).ifPresent(user -> {
            user.setTotalSales((user.getTotalSales() != null ? user.getTotalSales() : 0) + 1);
            userRepository.save(user);
        });
    }

    @Override
    @Transactional
    public void updateUserReputation(String userUuid, Double saleAmount) {
        User user = userRepository.findByUuid(userUuid);
        if (user != null) {
            int totalSales = user.getTotalSales() != null ? user.getTotalSales() : 0;
            double currentRating = user.getSellerRating() != null ? user.getSellerRating() : 4.0;

            double newRating = ((currentRating * totalSales) + 5.0) / (totalSales + 1);
            user.setSellerRating(Math.round(newRating * 10.0) / 10.0);
            user.setTotalSales(totalSales + 1);
            userRepository.save(user);

            applicationEventPublisher.publishEvent(new UserReputationUpdatedEvent(
                    UUID.randomUUID(), user.getId(), user.getUuid(),
                    user.getSellerRating(), user.getTotalSales(), Instant.now()));
        }
    }

    private tn.esprit.autoloc.user.dto.UserDto mapToDto(User user) {
        return new tn.esprit.autoloc.user.dto.UserDto(
                user.getId(),
                user.getUuid(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhone(),
                user.getAddress(),
                user.getActive(),
                user.getSuspended(),
                user.getSellerRating(),
                user.getTotalSales(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
