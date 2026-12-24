package tn.esprit.autoloc.order.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import tn.esprit.autoloc.order.security.JwtTokenExtractor;

@Configuration
@Slf4j
public class RabbitMQConfig {

    @Value("${app.rabbitmq.exchange:autohub.order.exchange}")
    private String orderExchangeName;

    @Value("${app.rabbitmq.dlx:autohub.order.dlx}")
    private String dlxName;

    @Value("${app.rabbitmq.dlq:autohub.order.dlq}")
    private String dlqName;

    @Value("${app.rabbitmq.queue.order-paid:order.paid.queue}")
    private String orderPaidQueueName;

    @Value("${app.rabbitmq.queue.order-delivered:order.delivered.queue}")
    private String orderDeliveredQueueName;

    @Value("${app.rabbitmq.queue.order-cancelled:order.cancelled.queue}")
    private String orderCancelledQueueName;

    @Value("${app.rabbitmq.queue.listing-changed:listing.changed.queue}")
    private String listingChangedQueueName;

    @Value("${app.rabbitmq.queue.payment-status:order.payment-status.queue}")
    private String paymentStatusQueueName;

    @Value("${app.rabbitmq.routing.order-paid:order.paid}")
    private String orderPaidRoutingKey;

    @Value("${app.rabbitmq.routing.order-delivered:order.delivered}")
    private String orderDeliveredRoutingKey;

    @Value("${app.rabbitmq.routing.order-cancelled:order.cancelled}")
    private String orderCancelledRoutingKey;

    @Value("${app.rabbitmq.routing.listing-changed:listing.changed}")
    private String listingChangedRoutingKey;

    @Bean
    public TopicExchange orderExchange() {
        return ExchangeBuilder.topicExchange(orderExchangeName).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(dlxName).durable(true).build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(dlqName).build();
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(dlqName);
    }

    // Durable queues without RabbitMQ-proprietary x-dead-letter-* arguments so both
    // native RabbitMQ and embedded AMQP 0-9-1 (Qpid Broker-J) bind cleanly.
    @Bean
    public Queue orderPaidQueue() {
        return QueueBuilder.durable(orderPaidQueueName).build();
    }

    @Bean
    public Queue orderDeliveredQueue() {
        return QueueBuilder.durable(orderDeliveredQueueName).build();
    }

    @Bean
    public Queue orderCancelledQueue() {
        return QueueBuilder.durable(orderCancelledQueueName).build();
    }

    @Bean
    public Queue listingChangedQueue() {
        return QueueBuilder.durable(listingChangedQueueName).build();
    }

    @Bean
    public Queue paymentStatusQueue() {
        return QueueBuilder.durable(paymentStatusQueueName).build();
    }

    @Bean
    public Binding orderPaidBinding() {
        return BindingBuilder.bind(orderPaidQueue()).to(orderExchange()).with(orderPaidRoutingKey);
    }

    @Bean
    public Binding orderDeliveredBinding() {
        return BindingBuilder.bind(orderDeliveredQueue()).to(orderExchange()).with(orderDeliveredRoutingKey);
    }

    @Bean
    public Binding orderCancelledBinding() {
        return BindingBuilder.bind(orderCancelledQueue()).to(orderExchange()).with(orderCancelledRoutingKey);
    }

    @Bean
    public Binding listingChangedBinding() {
        return BindingBuilder.bind(listingChangedQueue()).to(orderExchange()).with(listingChangedRoutingKey);
    }

    @Bean
    public Binding listingsStockOutBinding() {
        return BindingBuilder.bind(listingChangedQueue()).to(orderExchange()).with("listings.stock.out");
    }

    @Bean
    public Binding listingsStockLowBinding() {
        return BindingBuilder.bind(listingChangedQueue()).to(orderExchange()).with("listings.stock.low");
    }

    @Bean
    public Binding listingsStockBackBinding() {
        return BindingBuilder.bind(listingChangedQueue()).to(orderExchange()).with("listings.stock.back");
    }

    @Bean
    public Binding paymentEventsBinding() {
        return BindingBuilder.bind(paymentStatusQueue()).to(orderExchange()).with("payment.#");
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        typeMapper.setTrustedPackages("*");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    /**
     * Propage automatiquement le jeton Bearer JWT dans l'en-tete AMQP "Authorization"
     * lors de toute publication asynchrone via RabbitTemplate.
     */
    @Bean
    public MessagePostProcessor jwtPropagationBeforePublishPostProcessor() {
        return message -> {
            JwtTokenExtractor.getCurrentBearerToken().ifPresent(bearerToken ->
                    message.getMessageProperties().setHeader(JwtTokenExtractor.authorizationHeaderName(), bearerToken)
            );
            return message;
        };
    }

    @Bean
    public RabbitTemplateCustomizer jwtRabbitTemplateCustomizer(
            MessagePostProcessor jwtPropagationBeforePublishPostProcessor) {
        return rabbitTemplate -> rabbitTemplate.addBeforePublishPostProcessors(jwtPropagationBeforePublishPostProcessor);
    }

    /**
     * Restaure le SecurityContext a partir de l'en-tete AMQP "Authorization" lors de la
     * consommation d'un message asynchrone RabbitMQ, puis nettoie le contexte en fin de traitement.
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory,
            JwtDecoder jwtDecoder,
            JwtAuthenticationConverter jwtAuthenticationConverter) {

        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);

        factory.setAfterReceivePostProcessors(message -> {
            Object authHeader = message.getMessageProperties().getHeader(JwtTokenExtractor.authorizationHeaderName());
            if (authHeader instanceof String headerValue && headerValue.startsWith("Bearer ")) {
                String token = headerValue.substring(7);
                try {
                    Jwt jwt = jwtDecoder.decode(token);
                    Authentication auth = jwtAuthenticationConverter.convert(jwt);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } catch (Exception ex) {
                    log.warn("Impossible de restaurer le SecurityContext depuis le message AMQP: {}", ex.getMessage());
                }
            }
            return message;
        });

        MethodInterceptor clearSecurityContextAdvice = invocation -> {
            try {
                return invocation.proceed();
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
        factory.setAdviceChain(clearSecurityContextAdvice);
        return factory;
    }
}
