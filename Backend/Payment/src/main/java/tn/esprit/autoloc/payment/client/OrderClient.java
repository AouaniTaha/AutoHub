package tn.esprit.autoloc.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Feign client mapped to the ORDER API currently published by Swagger. */
@FeignClient(name = "ORDER", path = "/api/orders")
public interface OrderClient {

    @GetMapping("/{id}")
    OrderDetails getOrder(@PathVariable("id") Long id);

    @PatchMapping("/{id}/status")
    OrderDetails updateOrderStatus(@PathVariable("id") Long id,
                                   @RequestBody UpdateOrderStatusRequest request);

    record UpdateOrderStatusRequest(String status) { }

    record OrderDetails(Long id, UUID buyerId, BigDecimal totalAmount, String status,
                        List<OrderItem> items) {
    }

    record OrderItem(Long id, Long listingId, String titleSnapshot, UUID sellerId,
                     BigDecimal unitPrice, Integer quantity, String reservationId) {
    }
}
