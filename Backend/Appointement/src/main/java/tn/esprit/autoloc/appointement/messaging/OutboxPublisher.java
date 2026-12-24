package tn.esprit.autoloc.appointement.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.appointement.model.OutboxEvent;
import tn.esprit.autoloc.appointement.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "autohub.outbox.publisher-enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelayString = "${autohub.outbox.delay-ms:5000}")
    public void publishPending() {
        for (OutboxEvent event : outboxEventRepository.findBySentAtIsNull()) {
            try {
                String routingKey = event.getType().toLowerCase(Locale.ROOT).replace('_', '.');
                rabbitTemplate.convertAndSend(RabbitTopologyConfig.EXCHANGE, routingKey, event.getPayload());
                event.setSentAt(OffsetDateTime.now());
                outboxEventRepository.save(event);
                log.info("Événement publié {} -> {}", event.getType(), routingKey);
            } catch (Exception ex) {
                log.warn("Publication RabbitMQ en attente pour {} : {}", event.getEventId(), ex.getMessage());
            }
        }
    }
}
