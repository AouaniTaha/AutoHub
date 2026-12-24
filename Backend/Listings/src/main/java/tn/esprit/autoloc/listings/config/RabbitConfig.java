package tn.esprit.autoloc.listings.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ de Listings.
 *
 * Entrant : order.paid / order.cancelled -> files listings.* (avec dead-letter queue)
 * Sortant : listings.reservation.expired, listings.stock.* publies sur l'exchange commun.
 */
@Configuration
@RequiredArgsConstructor
public class RabbitConfig {

    private final ListingsProperties props;

    // Exchange commun declare en TopicExchange durable (aligne avec Order : autohub.order.exchange)
    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(props.rabbit().exchange(), true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(props.rabbit().deadLetterExchange(), true, false);
    }

    // ---------- OrderPaid ----------

    @Bean
    public Queue orderPaidQueue() {
        return withDeadLetter(props.rabbit().orderPaidQueue());
    }

    @Bean
    public Queue orderPaidDlq() {
        return QueueBuilder.durable(props.rabbit().orderPaidQueue() + ".dlq").build();
    }

    @Bean
    public Binding orderPaidBinding() {
        return BindingBuilder.bind(orderPaidQueue()).to(eventsExchange()).with(props.rabbit().orderPaidKey());
    }

    @Bean
    public Binding orderPaidDlqBinding() {
        return BindingBuilder.bind(orderPaidDlq()).to(deadLetterExchange())
                .with(props.rabbit().orderPaidQueue() + ".dlq");
    }

    // ---------- OrderCancelled ----------

    @Bean
    public Queue orderCancelledQueue() {
        return withDeadLetter(props.rabbit().orderCancelledQueue());
    }

    @Bean
    public Queue orderCancelledDlq() {
        return QueueBuilder.durable(props.rabbit().orderCancelledQueue() + ".dlq").build();
    }

    @Bean
    public Binding orderCancelledBinding() {
        return BindingBuilder.bind(orderCancelledQueue()).to(eventsExchange())
                .with(props.rabbit().orderCancelledKey());
    }

    @Bean
    public Binding orderCancelledDlqBinding() {
        return BindingBuilder.bind(orderCancelledDlq()).to(deadLetterExchange())
                .with(props.rabbit().orderCancelledQueue() + ".dlq");
    }

    // ---------- JSON ----------

    /**
     * JSON pour les messages entrants et sortants.
     * TypePrecedence.INFERRED : on utilise le type du parametre du listener et on ignore l'en-tete
     * __TypeId__ envoye par Order (qui reference une classe absente du classpath de Listings).
     */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        typeMapper.setTrustedPackages("*");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    private Queue withDeadLetter(String name) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", props.rabbit().deadLetterExchange())
                .withArgument("x-dead-letter-routing-key", name + ".dlq")
                .build();
    }
}
