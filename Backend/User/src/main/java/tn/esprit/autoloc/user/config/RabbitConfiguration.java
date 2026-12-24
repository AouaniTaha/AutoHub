package tn.esprit.autoloc.user.config;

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
    public static final String USER_INTEGRATION_QUEUE = "user.integration.events";
    public static final String USER_INTEGRATION_DLQ = "user.integration.events.dead";
    private static final String DEAD_LETTER_EXCHANGE = "autohub.events.dlx";
    private static final String DEAD_LETTER_ROUTING_KEY = "user.integration.events.dead";

    @Bean
    public TopicExchange autohubEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue userIntegrationEventsQueue() {
        return new Queue(USER_INTEGRATION_QUEUE, true, false, false,
                Map.of("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
                        "x-dead-letter-routing-key", DEAD_LETTER_ROUTING_KEY));
    }

    @Bean
    public DirectExchange userDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue userIntegrationDeadLetterQueue() {
        return new Queue(USER_INTEGRATION_DLQ, true);
    }

    @Bean
    public Binding deadLetterBinding(@Qualifier("userIntegrationDeadLetterQueue") Queue userIntegrationDeadLetterQueue,
                                    DirectExchange userDeadLetterExchange) {
        return BindingBuilder.bind(userIntegrationDeadLetterQueue)
                .to(userDeadLetterExchange).with(DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public Binding vehicleStatusChangedBinding(@Qualifier("userIntegrationEventsQueue") Queue userIntegrationEventsQueue,
                                              TopicExchange autohubEventsExchange) {
        return BindingBuilder.bind(userIntegrationEventsQueue)
                .to(autohubEventsExchange).with("vehicle.status.changed");
    }

    @Bean
    public Binding paymentCompletedBinding(@Qualifier("userIntegrationEventsQueue") Queue userIntegrationEventsQueue,
                                           TopicExchange autohubEventsExchange) {
        return BindingBuilder.bind(userIntegrationEventsQueue)
                .to(autohubEventsExchange).with("payment.completed");
    }

    @Bean
    public Jackson2JsonMessageConverter rabbitMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
