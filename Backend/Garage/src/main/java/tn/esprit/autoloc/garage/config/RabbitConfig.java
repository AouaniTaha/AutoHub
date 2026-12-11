package tn.esprit.autoloc.garage.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Event topology.
 *
 * <p>Each producer owns its exchange, so Garage binds to the producer's exchange
 * with the producer's routing key rather than inventing a shared one:
 * <pre>
 *   autohub.appointments   appointment.completed -> garage.appointment.completed.q
 *                          appointment.cancelled -> garage.appointment.cancelled.q
 *   autohub.order.exchange listing.changed       -> garage.listing.changed.q
 *   autohub.events         garage.service.updated (Garage is the producer here)
 * </pre>
 *
 * <p>Queues are declared without {@code x-dead-letter-exchange}: the team broker
 * rejects that argument ({@code Unsupported queue declare argument(s)}). A rejected
 * message is dropped after the listener retries, not routed to a DLQ.
 */
@Configuration
public class RabbitConfig {

    /** Exchange Garage publishes to. */
    public static final String EXCHANGE = "autohub.events";

    /** Exchange owned by APPOINTMENT. */
    public static final String APPOINTMENT_EXCHANGE = "autohub.appointments";

    /** Exchange owned by ORDER. */
    public static final String ORDER_EXCHANGE = "autohub.order.exchange";

    public static final String QUEUE_LISTING_CHANGED = "garage.listing.changed.q";
    public static final String QUEUE_COMPLETED = "garage.appointment.completed.q";
    public static final String QUEUE_CANCELLED = "garage.appointment.cancelled.q";

    public static final String RK_LISTING_CHANGED = "listing.changed";
    public static final String RK_COMPLETED = "appointment.completed";
    public static final String RK_CANCELLED = "appointment.cancelled";
    public static final String RK_CATALOG_CHANGED = "garage.service.updated";

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange appointmentExchange() {
        return new TopicExchange(APPOINTMENT_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(ORDER_EXCHANGE, true, false);
    }

    @Bean
    public Queue listingChangedQueue() {
        return QueueBuilder.durable(QUEUE_LISTING_CHANGED).build();
    }

    @Bean
    public Queue completedQueue() {
        return QueueBuilder.durable(QUEUE_COMPLETED).build();
    }

    @Bean
    public Queue cancelledQueue() {
        return QueueBuilder.durable(QUEUE_CANCELLED).build();
    }

    @Bean
    public Binding listingChangedBinding(Queue listingChangedQueue, TopicExchange orderExchange) {
        return BindingBuilder.bind(listingChangedQueue).to(orderExchange).with(RK_LISTING_CHANGED);
    }

    @Bean
    public Binding completedBinding(Queue completedQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(completedQueue).to(appointmentExchange).with(RK_COMPLETED);
    }

    @Bean
    public Binding cancelledBinding(Queue cancelledQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(cancelledQueue).to(appointmentExchange).with(RK_CANCELLED);
    }
}
