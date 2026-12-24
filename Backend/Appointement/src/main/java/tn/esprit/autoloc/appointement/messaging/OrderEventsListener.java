package tn.esprit.autoloc.appointement.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Listeners RabbitMQ pour les événements publiés par ORDER (order.paid, order.cancelled).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "autohub.outbox.publisher-enabled", havingValue = "true", matchIfMissing = true)
public class OrderEventsListener {

    private final OrderEventService orderEventService;

    @RabbitListener(queues = RabbitTopologyConfig.ORDER_PAID_QUEUE)
    public void onOrderPaid(Message message) {
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        String messageId = message.getMessageProperties() != null
                ? message.getMessageProperties().getMessageId()
                : null;
        log.info("Événement order.paid reçu : {}", payload);
        orderEventService.handleOrderPaid(payload, messageId);
    }

    @RabbitListener(queues = RabbitTopologyConfig.ORDER_CANCELLED_QUEUE)
    public void onOrderCancelled(Message message) {
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        String messageId = message.getMessageProperties() != null
                ? message.getMessageProperties().getMessageId()
                : null;
        log.info("Événement order.cancelled reçu : {}", payload);
        orderEventService.handleOrderCancelled(payload, messageId);
    }
}
