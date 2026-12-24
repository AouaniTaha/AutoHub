package tn.esprit.autoloc.garage.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.garage.config.RabbitConfig;

import java.time.Instant;
import java.util.List;

/**
 * Publishes committed outbox rows to RabbitMQ. At-least-once by design: a crash
 * between publish and mark-sent republishes, which is why every consumer
 * deduplicates on eventId.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository repository;
    private final RabbitTemplate rabbitTemplate;

    public OutboxRelay(OutboxRepository repository, RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${garage.outbox.relay-delay-ms:2000}")
    public void publishPending() {
        List<OutboxMessage> pending = repository.findTop50BySentAtIsNullOrderByCreatedAtAsc();
        for (OutboxMessage message : pending) {
            try {
                rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, message.getRoutingKey(),
                        message.getPayload(),
                        m -> {
                            m.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                            m.getMessageProperties().setMessageId(message.getId().toString());
                            m.getMessageProperties().setContentType("application/json");
                            if (message.getAuthToken() != null) {
                                m.getMessageProperties().setHeader("Authorization",
                                        "Bearer " + message.getAuthToken());
                            }
                            return m;
                        });
                message.setSentAt(Instant.now());
                repository.save(message);
            } catch (RuntimeException e) {
                log.warn("Outbox publish failed for {} ({}): {}", message.getId(), message.getRoutingKey(), e.toString());
                return;
            }
        }
    }
}
