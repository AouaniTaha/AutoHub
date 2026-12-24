package tn.esprit.autoloc.order.client;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.order.client.dto.*;
import tn.esprit.autoloc.order.exception.ExternalServiceException;
import tn.esprit.autoloc.order.exception.ResourceNotFoundException;

import java.util.UUID;

/**
 * Facade resiliente pour toutes les communications synchrones sortantes d'Order
 * vers les microservices pairs (USER, LISTINGS, PAYMENT).
 *
 * Chaque appel combine :
 *  - @Retry (backoff exponentiel borne pour les pannes reseau transitoires)
 *  - @CircuitBreaker (ouverture rapide si le service pair est hors ligne)
 *  - Fallback propre (degradation maitrisee ou ExternalServiceException HTTP 503)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ResilientPeerGateway {

    private final UserClient userClient;
    private final ListingsClient listingsClient;
    private final PaymentClient paymentClient;

    // ==================== USER MS ====================

    @CircuitBreaker(name = "userService", fallbackMethod = "getUserFallback")
    @Retry(name = "userService")
    public UserDto getUserById(UUID buyerId) {
        UserDto user = userClient.getUserById(buyerId);
        if (user == null) {
            return buildGuestUser(buyerId);
        }
        return user;
    }

    @SuppressWarnings("unused")
    private UserDto getUserFallback(UUID buyerId, Throwable cause) {
        log.warn("[RESILIENCE][USER] Peer microservice unavailable for buyerId={} ({}: {}). Returning degraded guest profile.",
                buyerId, cause.getClass().getSimpleName(), cause.getMessage());
        return buildGuestUser(buyerId);
    }

    private UserDto buildGuestUser(UUID buyerId) {
        return UserDto.builder()
                .uuid(buyerId)
                .firstName("AutoHub")
                .lastName("Guest")
                .email("guest@autohub.tn")
                .active(true)
                .suspended(false)
                .build();
    }

    // ==================== LISTINGS MS ====================

    @CircuitBreaker(name = "listingsService", fallbackMethod = "getListingFallback")
    @Retry(name = "listingsService")
    public ListingDto getListingById(Long listingId) {
        try {
            ListingDto listing = listingsClient.getListingById(listingId);
            if (listing == null) {
                throw new ResourceNotFoundException("Annonce introuvable dans LISTINGS avec l'id : " + listingId);
            }
            return listing;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Annonce introuvable dans LISTINGS avec l'id : " + listingId);
        }
    }

    @SuppressWarnings("unused")
    private ListingDto getListingFallback(Long listingId, Throwable cause) {
        if (cause instanceof ResourceNotFoundException notFound) {
            throw notFound;
        }
        log.warn("[RESILIENCE][LISTINGS] Peer microservice offline while fetching listingId={} ({}: {}).",
                listingId, cause.getClass().getSimpleName(), cause.getMessage());
        throw new ExternalServiceException(
                "Microservice LISTINGS indisponible (circuit-breaker/fallback) pour l'annonce " + listingId
                        + " : " + cause.getMessage(), cause);
    }

    @CircuitBreaker(name = "listingsService", fallbackMethod = "reserveStockFallback")
    @Retry(name = "listingsService")
    public StockReservationResponse reserveStock(Long listingId, StockReservationRequest request) {
        return listingsClient.reserveStock(listingId, request);
    }

    @SuppressWarnings("unused")
    private StockReservationResponse reserveStockFallback(Long listingId, StockReservationRequest request, Throwable cause) {
        log.warn("[RESILIENCE][LISTINGS] Peer microservice offline during reserveStock(listingId={}) ({}: {}).",
                listingId, cause.getClass().getSimpleName(), cause.getMessage());
        throw new ExternalServiceException(
                "Microservice LISTINGS indisponible lors de la reservation du stock pour l'annonce " + listingId
                        + " : " + cause.getMessage(), cause);
    }

    @CircuitBreaker(name = "listingsService", fallbackMethod = "releaseReservationFallback")
    @Retry(name = "listingsService")
    public void releaseReservation(String reservationId) {
        listingsClient.releaseReservation(reservationId);
    }

    @SuppressWarnings("unused")
    private void releaseReservationFallback(String reservationId, Throwable cause) {
        log.warn("[RESILIENCE][LISTINGS] Peer microservice offline during releaseReservation({}) ({}: {}).",
                reservationId, cause.getClass().getSimpleName(), cause.getMessage());
        throw new ExternalServiceException(
                "Microservice LISTINGS indisponible lors de la liberation de la reservation " + reservationId
                        + " : " + cause.getMessage(), cause);
    }

    // ==================== PAYMENT MS ====================

    @CircuitBreaker(name = "paymentService", fallbackMethod = "processPaymentFallback")
    @Retry(name = "paymentService")
    public PaymentResponse processPayment(PaymentRequest request) {
        return paymentClient.processPayment(request);
    }

    @SuppressWarnings("unused")
    private PaymentResponse processPaymentFallback(PaymentRequest request, Throwable cause) {
        log.warn("[RESILIENCE][PAYMENT] Peer microservice offline during processPayment(orderId={}) ({}: {}).",
                request.getOrderId(), cause.getClass().getSimpleName(), cause.getMessage());
        throw new ExternalServiceException(
                "Microservice PAYMENT indisponible lors du paiement de la commande " + request.getOrderId()
                        + " : " + cause.getMessage(), cause);
    }

    @CircuitBreaker(name = "paymentService", fallbackMethod = "getOrderPaymentStatusFallback")
    @Retry(name = "paymentService")
    public OrderPaymentStatusDto getOrderPaymentStatus(Long orderId) {
        try {
            return paymentClient.getOrderPaymentStatus(orderId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Aucun paiement trouve dans PAYMENT pour la commande : " + orderId);
        }
    }

    @SuppressWarnings("unused")
    private OrderPaymentStatusDto getOrderPaymentStatusFallback(Long orderId, Throwable cause) {
        if (cause instanceof ResourceNotFoundException notFound) {
            throw notFound;
        }
        log.warn("[RESILIENCE][PAYMENT] Peer microservice offline during getOrderPaymentStatus(orderId={}) ({}: {}).",
                orderId, cause.getClass().getSimpleName(), cause.getMessage());
        throw new ExternalServiceException(
                "Microservice PAYMENT indisponible pour la commande " + orderId + " : " + cause.getMessage(), cause);
    }

    @CircuitBreaker(name = "paymentService", fallbackMethod = "refundPaymentFallback")
    @Retry(name = "paymentService")
    public PaymentResponse refundPayment(Long paymentId) {
        return paymentClient.refundPayment(paymentId);
    }

    @SuppressWarnings("unused")
    private PaymentResponse refundPaymentFallback(Long paymentId, Throwable cause) {
        log.warn("[RESILIENCE][PAYMENT] Peer microservice offline during refundPayment(paymentId={}) ({}: {}).",
                paymentId, cause.getClass().getSimpleName(), cause.getMessage());
        throw new ExternalServiceException(
                "Microservice PAYMENT indisponible lors du remboursement #" + paymentId + " : " + cause.getMessage(), cause);
    }
}
