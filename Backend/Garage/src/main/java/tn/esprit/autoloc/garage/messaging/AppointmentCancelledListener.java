package tn.esprit.autoloc.garage.messaging;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.garage.config.RabbitConfig;
import tn.esprit.autoloc.garage.domain.GarageActivity;

/** Async feature 2: a cancelled appointment is recorded so lost work is visible. */
@Component
public class AppointmentCancelledListener {

    private final AppointmentCompletedListener delegate;

    public AppointmentCancelledListener(AppointmentCompletedListener delegate) {
        this.delegate = delegate;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_CANCELLED)
    public void onMessage(Message message) {
        delegate.handle(message, GarageActivity.Kind.CANCELLED, "APPOINTMENT_CANCELLED");
    }
}
