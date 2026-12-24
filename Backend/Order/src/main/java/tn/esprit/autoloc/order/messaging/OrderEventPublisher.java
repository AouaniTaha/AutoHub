package tn.esprit.autoloc.order.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.order.domain.entity.OrderOutboxEvent;
import tn.esprit.autoloc.order.domain.enums.OutboxStatus;
import tn.esprit.autoloc.order.messaging.event.ListingChangedEvent;
import tn.esprit.autoloc.order.messaging.event.OrderCancelledEvent;
import tn.esprit.autoloc.order.messaging.event.OrderDeliveredEvent;
import tn.esprit.autoloc.order.messaging.event.OrderPaidEvent;
import tn.esprit.autoloc.order.messaging.event.PaymentStatusEvent;
import tn.esprit.autoloc.order.repository.OrderOutboxEventRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final OrderOutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.rabbitmq.exchange:autohub.order.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.routing.order-paid:order.paid}")
    private String orderPaidRoutingKey;

    @Value("${app.rabbitmq.routing.order-delivered:order.delivered}")
    private String orderDeliveredRoutingKey;

    @Value("${app.rabbitmq.routing.order-cancelled:order.cancelled}")
    private String orderCancelledRoutingKey;

    @Value("${app.rabbitmq.routing.listing-changed:listing.changed}")
    private String listingChangedRoutingKey;

    public OrderOutboxEvent publishOrderPaid(OrderPaidEvent event) {
        return saveAndPublish("OrderPaid", orderPaidRoutingKey, String.valueOf(event.getOrderId()), event);
    }

    public OrderOutboxEvent publishOrderDelivered(OrderDeliveredEvent event) {
        return saveAndPublish("OrderDelivered", orderDeliveredRoutingKey, String.valueOf(event.getOrderId()), event);
    }

    public OrderOutboxEvent publishOrderCancelled(OrderCancelledEvent event) {
        return saveAndPublish("OrderCancelled", orderCancelledRoutingKey, String.valueOf(event.getOrderId()), event);
    }

    public OrderOutboxEvent publishListingChanged(ListingChangedEvent event) {
        return saveAndPublish("ListingChanged", listingChangedRoutingKey, String.valueOf(event.getListingId()), event);
    }

    public OrderOutboxEvent publishPaymentStatus(PaymentStatusEvent event) {
        String key = "payment." + (event.getStatus() != null ? event.getStatus().toLowerCase() : "updated");
        return saveAndPublish("PaymentStatus", key, String.valueOf(event.getOrderId()), event);
    }

    private OrderOutboxEvent saveAndPublish(String eventType, String routingKey, String aggregateId, Object payloadObj) {
        String jsonPayload = serialize(payloadObj);
        OrderOutboxEvent outbox = outboxRepository.save(OrderOutboxEvent.builder()
                .eventType(eventType)
                .routingKey(routingKey)
                .aggregateId(aggregateId)
                .payload(jsonPayload)
                .status(OutboxStatus.PENDING)
                .build());

        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, payloadObj);
            outbox.setStatus(OutboxStatus.PUBLISHED);
            log.info("Published {} event for aggregateId={} to exchange={} routingKey={}", eventType, aggregateId, exchange, routingKey);
        } catch (Exception ex) {
            outbox.setStatus(OutboxStatus.FAILED);
            log.warn("RabbitMQ unavailable while publishing {} for aggregateId={}: {}. Stored in outbox.",
                    eventType, aggregateId, ex.getMessage());
        }

        return outboxRepository.save(outbox);
    }

    private String serialize(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return obj.toString();
        }
    }
}
