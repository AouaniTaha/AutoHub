package tn.esprit.autoloc.vehicle.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

import java.util.Map;

@Configuration
public class RabbitConfiguration {

    public static final String EVENTS_EXCHANGE = "autohub.events";
    public static final String VEHICLE_INTEGRATION_QUEUE = "vehicle.integration.events";
    public static final String VEHICLE_INTEGRATION_DLQ = "vehicle.integration.events.dead";
    private static final String DEAD_LETTER_EXCHANGE = "autohub.events.dlx";
    private static final String DEAD_LETTER_ROUTING_KEY = "vehicle.integration.events.dead";

    @Bean
    public TopicExchange autohubEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue vehicleIntegrationEventsQueue() {
        return new Queue(VEHICLE_INTEGRATION_QUEUE, true, false, false,
                Map.of("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
                        "x-dead-letter-routing-key", DEAD_LETTER_ROUTING_KEY));
    }

    @Bean
    public DirectExchange vehicleDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue vehicleIntegrationDeadLetterQueue() {
        return new Queue(VEHICLE_INTEGRATION_DLQ, true);
    }

    @Bean
    public Binding deadLetterBinding(@Qualifier("vehicleIntegrationDeadLetterQueue") Queue vehicleIntegrationDeadLetterQueue,
                                    DirectExchange vehicleDeadLetterExchange) {
        return BindingBuilder.bind(vehicleIntegrationDeadLetterQueue)
                .to(vehicleDeadLetterExchange).with(DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public Binding paymentCompletedBinding(@Qualifier("vehicleIntegrationEventsQueue") Queue vehicleIntegrationEventsQueue,
                                           TopicExchange autohubEventsExchange) {
        return BindingBuilder.bind(vehicleIntegrationEventsQueue)
                .to(autohubEventsExchange).with("payment.completed");
    }

    @Bean
    public Binding paymentFailedBinding(@Qualifier("vehicleIntegrationEventsQueue") Queue vehicleIntegrationEventsQueue,
                                        TopicExchange autohubEventsExchange) {
        return BindingBuilder.bind(vehicleIntegrationEventsQueue)
                .to(autohubEventsExchange).with("payment.failed");
    }

    @Bean
    public Binding orderCancelledBinding(@Qualifier("vehicleIntegrationEventsQueue") Queue vehicleIntegrationEventsQueue,
                                         TopicExchange autohubEventsExchange) {
        return BindingBuilder.bind(vehicleIntegrationEventsQueue)
                .to(autohubEventsExchange).with("order.cancelled");
    }

    @Bean
    public Jackson2JsonMessageConverter rabbitMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
