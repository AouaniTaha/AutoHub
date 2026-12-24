package tn.esprit.autoloc.user.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.user.config.RabbitConfiguration;
import tn.esprit.autoloc.user.service.UserWorkflowService;

import java.util.Map;

import static org.springframework.amqp.support.AmqpHeaders.RECEIVED_ROUTING_KEY;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserEventConsumer {

    private final UserWorkflowService userWorkflowService;

    @RabbitListener(queues = RabbitConfiguration.USER_INTEGRATION_QUEUE)
    public void consume(Map<String, Object> payload,
                        @Header(RECEIVED_ROUTING_KEY) String routingKey) {
        Long userId = optionalLong(payload, "userId");
        String userUuid = optionalString(payload, "userUuid");
        Long vehicleId = optionalLong(payload, "vehicleId");

        switch (routingKey) {
            case "vehicle.status.changed" -> handleVehicleStatusChanged(userId, userUuid, vehicleId, payload);
            case "payment.completed" -> handlePaymentCompleted(userId, userUuid, payload);
            default -> log.warn("Unsupported user event: {}", routingKey);
        }
    }

    private void handleVehicleStatusChanged(Long userId, String userUuid, Long vehicleId, Map<String, Object> payload) {
        String previousStatus = optionalString(payload, "previousStatus");
        String newStatus = firstNonNull(
                optionalString(payload, "newStatus"), optionalString(payload, "status"));

        Long sellerId = userId != null ? userId : optionalLong(payload, "ownerId");
        if ("SOLD".equals(newStatus)) {
            if (userUuid != null) {
                userWorkflowService.incrementUserSales(userUuid);
            } else if (sellerId != null) {
                userWorkflowService.incrementUserSales(sellerId);
            }
        }
    }

    private void handlePaymentCompleted(Long userId, String userUuid, Map<String, Object> payload) {
        Long newOwnerId = optionalLong(payload, "newOwnerId");
        Double amount = optionalDouble(payload, "amount");

        if (userUuid != null && amount != null) {
            userWorkflowService.updateUserReputation(userUuid, amount);
        }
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

    private String optionalString(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        return value != null ? value.toString() : null;
    }

    private String firstNonNull(String first, String second) {
        return first != null ? first : second;
    }

    private Double optionalDouble(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Double.valueOf(text);
        }
        return null;
    }
}
