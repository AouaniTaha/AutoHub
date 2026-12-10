package tn.esprit.autoloc.appointement.messaging;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Copie locale pour la démo : prouve que le message est bien arrivé dans RabbitMQ
 * même si Garage et Vehicle ne consomment pas encore.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "autohub.outbox.publisher-enabled", havingValue = "true", matchIfMissing = true)
public class AppointmentEventListener {

    @RabbitListener(queues = RabbitTopologyConfig.COPY_QUEUE)
    public void onAppointmentEvent(String payload) {
        log.info("Événement reçu sur {} : {}", RabbitTopologyConfig.COPY_QUEUE, payload);
    }
}
