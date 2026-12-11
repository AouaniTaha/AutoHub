package tn.esprit.autoloc.garage.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.autoloc.garage.client.dto.PaymentDto;
import tn.esprit.autoloc.garage.client.dto.PaymentRequestDto;

/**
 * PAYMENT microservice. Resolved through Eureka by default; {@code garage.payment.url}
 * overrides the base URL so the integration can be exercised without registering
 * a second PAYMENT instance in the shared registry.
 */
@FeignClient(name = "PAYMENT", path = "/api", url = "${garage.payment.url:}")
public interface PaymentClient {

    @PostMapping("/payments")
    PaymentDto create(@RequestBody PaymentRequestDto request);

    @GetMapping("/payments/{id}")
    PaymentDto byId(@PathVariable("id") long id);
}
