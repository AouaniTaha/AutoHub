package tn.esprit.autoloc.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.autoloc.order.client.dto.OrderPaymentStatusDto;
import tn.esprit.autoloc.order.client.dto.PaymentRequest;
import tn.esprit.autoloc.order.client.dto.PaymentResponse;

import java.util.Map;

@FeignClient(name = "PAYMENT", url = "${feign.client.url.payment:}", path = "/api/payments")
public interface PaymentClient {

    @PostMapping
    PaymentResponse processPayment(@RequestBody PaymentRequest request);

    @GetMapping("/orders/{orderId}/status")
    OrderPaymentStatusDto getOrderPaymentStatus(@PathVariable("orderId") Long orderId);

    @PostMapping("/{id}/refund")
    PaymentResponse refundPayment(@PathVariable("id") Long paymentId);

    @PostMapping("/{id}/process")
    PaymentResponse triggerProcess(@PathVariable("id") Long paymentId,
                                   @RequestBody(required = false) Map<String, Object> body);
}
