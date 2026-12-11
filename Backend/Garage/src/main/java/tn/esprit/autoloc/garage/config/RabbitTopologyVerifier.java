package tn.esprit.autoloc.garage.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares exchanges and bindings explicitly so delivery does not depend on the
 * listener container's declare path (the team broker ignores some of it).
 *
 * <p>Best-effort by contract: a broker outage must not stop the HTTP API from
 * starting. Failures are logged and the application continues.
 */
@Configuration
public class RabbitTopologyVerifier {

    private static final Logger log = LoggerFactory.getLogger(RabbitTopologyVerifier.class);

    @Bean
    @ConditionalOnProperty(name = "garage.rabbit.bindings.enabled", havingValue = "true", matchIfMissing = true)
    ApplicationRunner verifyRabbitBindings(AmqpAdmin admin,
                                          Queue listingChangedQueue,
                                          Queue completedQueue,
                                          Queue cancelledQueue) {
        return args -> {
            declareExchange(admin, RabbitConfig.EXCHANGE);
            declareExchange(admin, RabbitConfig.APPOINTMENT_EXCHANGE);
            declareExchange(admin, RabbitConfig.ORDER_EXCHANGE);

            declare(admin, RabbitConfig.ORDER_EXCHANGE, listingChangedQueue, RabbitConfig.RK_LISTING_CHANGED);
            declare(admin, RabbitConfig.APPOINTMENT_EXCHANGE, completedQueue, RabbitConfig.RK_COMPLETED);
            declare(admin, RabbitConfig.APPOINTMENT_EXCHANGE, cancelledQueue, RabbitConfig.RK_CANCELLED);
        };
    }

    private void declareExchange(AmqpAdmin admin, String name) {
        try {
            admin.declareExchange(new TopicExchange(name, true, false));
        } catch (RuntimeException e) {
            log.warn("Rabbit exchange {} not declared, broker unavailable: {}", name, e.toString());
        }
    }

    private void declare(AmqpAdmin admin, String exchangeName, Queue queue, String routingKey) {
        try {
            admin.declareQueue(queue);
            TopicExchange exchange = new TopicExchange(exchangeName, true, false);
            Binding binding = BindingBuilder.bind(queue).to(exchange).with(routingKey);
            admin.declareBinding(binding);
            log.info("Rabbit binding declared: {} -> {} ({})", queue.getName(), exchangeName, routingKey);
        } catch (RuntimeException e) {
            log.warn("Rabbit binding failed for {} -> {} ({}): {}",
                    queue.getName(), exchangeName, routingKey, e.toString());
        }
    }
}
