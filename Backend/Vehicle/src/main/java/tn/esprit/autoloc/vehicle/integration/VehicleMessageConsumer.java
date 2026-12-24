package tn.esprit.autoloc.vehicle.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.vehicle.config.RabbitConfiguration;
import tn.esprit.autoloc.vehicle.service.impl.VehicleWorkflowService;

import java.util.Map;

import static org.springframework.amqp.support.AmqpHeaders.RECEIVED_ROUTING_KEY;

@Component
@RequiredArgsConstructor
public class VehicleMessageConsumer {

    private final VehicleWorkflowService vehicleWorkflowService;

    @RabbitListener(queues = RabbitConfiguration.VEHICLE_INTEGRATION_QUEUE)
    public void consume(Map<String, Object> payload,
                        @Header(RECEIVED_ROUTING_KEY) String routingKey) {
        Long vehicleId = requiredLong(payload, "vehicleId");
        Long orderId = optionalLong(payload, "orderId");
        switch (routingKey) {
            case "payment.completed" -> vehicleWorkflowService.onPaymentCompleted(
                    vehicleId, orderId, firstPresent(payload, "newOwnerId", "buyerId", "ownerId"));
            case "payment.failed", "order.cancelled" ->
                    vehicleWorkflowService.releaseReservation(vehicleId, orderId);
            default -> throw new IllegalArgumentException("Unsupported vehicle event: " + routingKey);
        }
    }

    private Long requiredLong(Map<String, Object> payload, String key) {
        Long value = optionalLong(payload, key);
        if (value == null) {
            throw new IllegalArgumentException("Event is missing required field: " + key);
        }
        return value;
    }

    private Long optionalLong(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Long.valueOf(text);
        }
        return null;
    }

    private Long firstPresent(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Long value = optionalLong(payload, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
