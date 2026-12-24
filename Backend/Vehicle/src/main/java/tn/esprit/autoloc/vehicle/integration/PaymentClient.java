package tn.esprit.autoloc.vehicle.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "payment")
public interface PaymentClient {

    @PostMapping("/api/payments")
    RemotePaymentDto createPayment(@RequestBody PaymentRequest request);

    @PostMapping("/api/payments/{id}/refund")
    void refund(@PathVariable("id") Long id);
}
