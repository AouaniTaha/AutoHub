package tn.esprit.autoloc.appointement.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Files locales de ce microservice (RabbitMQ sur cette machine).
 * Envoi : exchange autohub.appointments.
 * Réception : queue appointment.events.
 * Les queues garage et vehicle sont aussi créées ici pour que les messages
 * envoyés aient une destination, même si ces services tournent ailleurs.
 */
@Configuration
public class RabbitTopologyConfig {

    public static final String EXCHANGE = "autohub.appointments";

    public static final String GARAGE_QUEUE = "garage.appointments";
    public static final String VEHICLE_QUEUE = "vehicle.appointments";
    public static final String COPY_QUEUE = "appointment.events";

    @Bean
    public TopicExchange appointmentExchange() {
        return new TopicExchange(EXCHANGE, true, false);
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
}
