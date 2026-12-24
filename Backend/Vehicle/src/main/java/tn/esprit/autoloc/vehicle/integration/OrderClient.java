package tn.esprit.autoloc.vehicle.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "order")
public interface OrderClient {

    @PostMapping("/api/orders")
    RemoteOrderDto createOrder(@RequestBody CreateOrderRequest request);

    @PostMapping("/api/orders/{id}/cancel-full")
    void cancelOrder(@PathVariable("id") Long id, @RequestBody CancelOrderRequest request);
}
