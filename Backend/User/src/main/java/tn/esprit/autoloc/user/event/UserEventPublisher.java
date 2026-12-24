package tn.esprit.autoloc.user.event;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.autoloc.user.config.RabbitConfiguration;

@Component
@RequiredArgsConstructor
public class UserEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishUserSuspended(UserSuspendedEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfiguration.EVENTS_EXCHANGE,
                "user.suspended", event.toMessage());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishUserReputationUpdated(UserReputationUpdatedEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfiguration.EVENTS_EXCHANGE,
                "user.reputation.updated", event.toMessage());
    }
}

