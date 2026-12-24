package tn.esprit.autoloc.appointement.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ du microservice APPOINTMENT.
 *
 * Exchanges :
 *  - autohub.appointments   (propriétaire : APPOINTMENT — publication Outbox)
 *  - autohub.events         (propriétaire : GARAGE — consommation garage.service.updated)
 *  - autohub.order.exchange (propriétaire : ORDER — consommation order.paid / order.cancelled)
 *
 * Note : les queues sont déclarées sans x-dead-letter-exchange pour rester
 * compatibles avec le broker AMQP partagé de l'équipe.
 */
@Configuration
public class RabbitTopologyConfig {

    // Async 1 — Exchange sortant (APPOINTMENT)
    public static final String EXCHANGE = "autohub.appointments";
    public static final String GARAGE_QUEUE = "garage.appointments";
    public static final String VEHICLE_QUEUE = "vehicle.appointments";
    public static final String COPY_QUEUE = "appointment.events";

    // Async 2 — Exchange GARAGE
    public static final String GARAGE_EVENTS_EXCHANGE = "autohub.events";
    public static final String RK_GARAGE_SERVICE_UPDATED = "garage.service.updated";
    public static final String GARAGE_SERVICE_UPDATED_QUEUE = "appointment.garage.service-updated";

    // Async 3 — Exchange ORDER
    public static final String ORDER_EVENTS_EXCHANGE = "autohub.order.exchange";
    public static final String RK_ORDER_PAID = "order.paid";
    public static final String RK_ORDER_CANCELLED = "order.cancelled";
    public static final String ORDER_PAID_QUEUE = "appointment.order.paid";
    public static final String ORDER_CANCELLED_QUEUE = "appointment.order.cancelled";

    @Bean
    public TopicExchange appointmentExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange garageEventsExchange() {
        return new TopicExchange(GARAGE_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange orderEventsExchange() {
        return new TopicExchange(ORDER_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue garageQueue() {
        return QueueBuilder.durable(GARAGE_QUEUE).build();
    }

    @Bean
    public Queue vehicleQueue() {
        return QueueBuilder.durable(VEHICLE_QUEUE).build();
    }

    @Bean
    public Queue appointmentCopyQueue() {
        return QueueBuilder.durable(COPY_QUEUE).build();
    }

    @Bean
    public Queue garageServiceUpdatedQueue() {
        return QueueBuilder.durable(GARAGE_SERVICE_UPDATED_QUEUE).build();
    }

    @Bean
    public Queue orderPaidQueue() {
        return QueueBuilder.durable(ORDER_PAID_QUEUE).build();
    }

    @Bean
    public Queue orderCancelledQueue() {
        return QueueBuilder.durable(ORDER_CANCELLED_QUEUE).build();
    }

    @Bean
    public Binding garageBooked(Queue garageQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(garageQueue).to(appointmentExchange).with("appointment.booked");
    }

    @Bean
    public Binding garageConfirmed(Queue garageQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(garageQueue).to(appointmentExchange).with("appointment.confirmed");
    }

    @Bean
    public Binding garageRescheduled(Queue garageQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(garageQueue).to(appointmentExchange).with("appointment.rescheduled");
    }

    @Bean
    public Binding garageCancelled(Queue garageQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(garageQueue).to(appointmentExchange).with("appointment.cancelled");
    }

    @Bean
    public Binding vehicleCompleted(Queue vehicleQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(vehicleQueue).to(appointmentExchange).with("appointment.completed");
    }

    @Bean
    public Binding appointmentCopy(Queue appointmentCopyQueue, TopicExchange appointmentExchange) {
        return BindingBuilder.bind(appointmentCopyQueue).to(appointmentExchange).with("appointment.#");
    }

    @Bean
    public Binding garageServiceUpdatedBinding(Queue garageServiceUpdatedQueue, TopicExchange garageEventsExchange) {
        return BindingBuilder.bind(garageServiceUpdatedQueue).to(garageEventsExchange).with(RK_GARAGE_SERVICE_UPDATED);
    }

    @Bean
    public Binding orderPaidBinding(Queue orderPaidQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(orderPaidQueue).to(orderEventsExchange).with(RK_ORDER_PAID);
    }

    @Bean
    public Binding orderCancelledBinding(Queue orderCancelledQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(orderCancelledQueue).to(orderEventsExchange).with(RK_ORDER_CANCELLED);
    }
}
