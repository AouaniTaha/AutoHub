package tn.esprit.autoloc.user.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "order", fallbackFactory = OrderClientFallbackFactory.class)
public interface OrderClient {

    @GetMapping("/api/orders/buyer/{buyerId}")
    List<RemoteOrderDto> getOrdersByBuyer(@PathVariable("buyerId") String buyerId);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RemoteOrderDto(Long id, String buyerId, Double totalAmount, String status,
                         String createdAt, List<OrderItem> items) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        record OrderItem(Long id, Long listingId, String titleSnapshot, String sellerId,
                        Double unitPrice, Integer quantity, String reservationId) {
        }
    }
}
