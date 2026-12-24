package tn.esprit.autoloc.listings.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.autoloc.listings.client.dto.OrderBuyerSummaryDto;
import tn.esprit.autoloc.listings.client.dto.OrderSummaryDto;
import tn.esprit.autoloc.listings.client.dto.SellerOrderStatsDto;

import java.util.List;

// Le nom Eureka est dans application.properties : listings.remote.order-service
@FeignClient(name = "${listings.remote.order-service}", contextId = "orderClient")
public interface OrderClient {

    @GetMapping("/api/orders/stats/seller/{sellerId}")
    SellerOrderStatsDto sellerStats(@PathVariable("sellerId") String sellerId);

    @GetMapping("/api/orders/recent")
    List<OrderSummaryDto> recent(@RequestParam("buyerId") String buyerId,
                                 @RequestParam("vehicleId") String vehicleId,
                                 @RequestParam("days") int days);

    @GetMapping("/api/orders/buyer/{buyerId}/summary")
    OrderBuyerSummaryDto byBuyer(@PathVariable("buyerId") String buyerId);
}
