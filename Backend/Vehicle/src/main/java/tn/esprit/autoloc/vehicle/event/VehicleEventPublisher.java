package tn.esprit.autoloc.vehicle.event;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.autoloc.vehicle.config.RabbitConfiguration;

@Component
@RequiredArgsConstructor
public class VehicleEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishStatusChanged(VehicleStatusChangedEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfiguration.EVENTS_EXCHANGE,
                "vehicle.status.changed", event.message());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishReservationExpired(VehicleReservationExpiredEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfiguration.EVENTS_EXCHANGE,
                "vehicle.reservation.expired", event.message());
    }
}
