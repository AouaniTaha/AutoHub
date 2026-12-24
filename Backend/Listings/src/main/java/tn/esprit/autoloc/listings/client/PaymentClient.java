package tn.esprit.autoloc.listings.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.autoloc.listings.client.dto.SellerPaymentStatsDto;

// Le nom Eureka est dans application.properties : listings.remote.payment-service
@FeignClient(name = "${listings.remote.payment-service}", contextId = "paymentClient")
public interface PaymentClient {

    @GetMapping("/api/payments/seller/{sellerId}/stats")
    SellerPaymentStatsDto sellerStats(@PathVariable("sellerId") String sellerId);
}
