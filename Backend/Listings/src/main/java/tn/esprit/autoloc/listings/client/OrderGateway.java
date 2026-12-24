package tn.esprit.autoloc.listings.client;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.listings.client.dto.OrderBuyerSummaryDto;
import tn.esprit.autoloc.listings.client.dto.OrderSummaryDto;
import tn.esprit.autoloc.listings.client.dto.SellerOrderStatsDto;
import tn.esprit.autoloc.listings.exception.ServiceUnavailableException;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderGateway {

    private final OrderClient client;

    public Optional<SellerOrderStatsDto> sellerStats(String sellerId) {
        try {
            return Optional.ofNullable(client.sellerStats(sellerId));
        } catch (FeignException.NotFound e) {
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("Appel Order (stats vendeur {}) en echec : {}", sellerId, e.toString());
            throw unavailable();
        }
    }

    public List<OrderSummaryDto> recentOrders(String buyerId, String vehicleId, int days) {
        try {
            List<OrderSummaryDto> res = client.recent(buyerId, vehicleId, days);
            return res == null ? List.of() : res;
        } catch (FeignException.NotFound e) {
            return List.of();
        } catch (RuntimeException e) {
            log.warn("Appel Order (commandes recentes) en echec : {}", e.toString());
            throw unavailable();
        }
    }

    public List<OrderSummaryDto> buyerOrders(String buyerId) {
        try {
            OrderBuyerSummaryDto res = client.byBuyer(buyerId);
            return res == null || res.orders() == null ? List.of() : res.orders();
        } catch (FeignException.NotFound e) {
            return List.of();
        } catch (RuntimeException e) {
            log.warn("Appel Order (commandes acheteur {}) en echec : {}", buyerId, e.toString());
            throw unavailable();
        }
    }

    private ServiceUnavailableException unavailable() {
        return new ServiceUnavailableException("ORDER_SERVICE_UNAVAILABLE",
                "Le service de commandes est indisponible, reessayez plus tard");
    }
}
