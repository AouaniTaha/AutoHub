package tn.esprit.autoloc.appointement.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Listener RabbitMQ pour les mises à jour du catalogue GARAGE (garage.service.updated).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "autohub.outbox.publisher-enabled", havingValue = "true", matchIfMissing = true)
public class GarageServiceUpdatedListener {

    private final GarageCatalogEventService catalogEventService;

    @RabbitListener(queues = RabbitTopologyConfig.GARAGE_SERVICE_UPDATED_QUEUE)
    public void onServiceUpdated(String payload) {
        log.info("Événement garage.service.updated reçu : {}", payload);
        catalogEventService.handleServiceUpdated(payload);
    }
}
