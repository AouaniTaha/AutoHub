package tn.esprit.rabbitmq;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.rabbitmq.config.EmbeddedAmqpBrokerConfig;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "broker.amqp.port=15674",
        "server.port=0"
})
class RabbitMqApplicationTests {

    @Autowired
    private EmbeddedAmqpBrokerConfig brokerConfig;

    @Test
    void contextLoadsAndAcceptsRabbitMqClients() {
        assertThat(brokerConfig.isRunning()).isTrue();

        CachingConnectionFactory cf = new CachingConnectionFactory("localhost", 15674);
        cf.setUsername("autohub");
        cf.setPassword("autohub123");
        cf.setVirtualHost("/");

        try {
            RabbitAdmin admin = new RabbitAdmin(cf);
            TopicExchange exchange = new TopicExchange("autohub.order.exchange", true, false);
            Queue queue = new Queue("test.order.paid.queue", true);
            admin.declareExchange(exchange);
            admin.declareQueue(queue);
            admin.declareBinding(BindingBuilder.bind(queue).to(exchange).with("order.paid"));

            RabbitTemplate template = new RabbitTemplate(cf);
            template.convertAndSend("autohub.order.exchange", "order.paid", "hello-rabbitmq");

            Object received = template.receiveAndConvert("test.order.paid.queue", 3000);
            assertThat(received).isEqualTo("hello-rabbitmq");
        } finally {
            cf.destroy();
        }
    }
}
