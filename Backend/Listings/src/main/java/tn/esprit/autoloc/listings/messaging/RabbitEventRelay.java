package tn.esprit.autoloc.listings.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.autoloc.listings.config.ListingsProperties;
import tn.esprit.autoloc.listings.events.ListingsEvent;

/**
 * Les services publient des evenements Spring (ApplicationEventPublisher) ; ce relais les envoie
 * a RabbitMQ APRES le commit : jamais d'evenement pour une transaction annulee.
 *
 * Limite connue : si le broker est coupe au moment de l'envoi, l'evenement est perdu (log d'erreur).
 * Pour une garantie totale il faudrait un "transactional outbox".
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RabbitEventRelay {

    private final RabbitTemplate rabbit;
    private final ListingsProperties props;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void relay(ListingsEvent event) {
        try {
            rabbit.convertAndSend(props.rabbit().exchange(), event.routingKey(), event);
            log.info("Evenement publie : {} -> {}", event.routingKey(), event);
        } catch (AmqpException e) {
            log.error("Echec de publication de {} : {}", event.routingKey(), e.toString());
        }
    }
}
