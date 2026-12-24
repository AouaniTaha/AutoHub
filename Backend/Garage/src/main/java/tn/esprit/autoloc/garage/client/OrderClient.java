package tn.esprit.autoloc.garage.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.autoloc.garage.client.dto.CheckoutOrderRequestDto;
import tn.esprit.autoloc.garage.client.dto.CheckoutOrderResponseDto;
import tn.esprit.autoloc.garage.client.dto.CreateOrderRequestDto;
import tn.esprit.autoloc.garage.client.dto.OrderDto;

/**
 * ORDER microservice. Resolved through Eureka by default; {@code garage.order.url}
 * overrides the base URL for local verification.
 */
@FeignClient(name = "ORDER", path = "/api", url = "${garage.order.url:}")
public interface OrderClient {

    @PostMapping("/orders")
    OrderDto create(@RequestBody CreateOrderRequestDto request);

    @PostMapping("/orders/checkout")
    CheckoutOrderResponseDto checkout(@RequestBody CheckoutOrderRequestDto request);

    @GetMapping("/orders/{id}")
    OrderDto byId(@PathVariable("id") long id);
}
