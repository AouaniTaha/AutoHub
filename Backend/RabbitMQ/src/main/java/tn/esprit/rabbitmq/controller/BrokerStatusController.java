package tn.esprit.rabbitmq.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.rabbitmq.config.EmbeddedAmqpBrokerConfig;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class BrokerStatusController {

    private final EmbeddedAmqpBrokerConfig brokerConfig;

    public BrokerStatusController(EmbeddedAmqpBrokerConfig brokerConfig) {
        this.brokerConfig = brokerConfig;
    }

    @GetMapping({"/", "/api/broker/status"})
    public Map<String, Object> status() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "AutoHub RabbitMQ (AMQP 0-9-1) Broker");
        response.put("status", brokerConfig.isRunning() ? "UP" : "DOWN");
        response.put("protocol", "AMQP 0-9-1 (RabbitMQ-compatible)");
        response.put("amqpPort", brokerConfig.getAmqpPort());
        response.put("tailscaleHost", brokerConfig.getBrokerHost());
        response.put("virtualHost", "/");
        response.put("springBootClientConfig", Map.of(
                "spring.rabbitmq.host", brokerConfig.getBrokerHost(),
                "spring.rabbitmq.port", brokerConfig.getAmqpPort(),
                "spring.rabbitmq.username", "autohub",
                "spring.rabbitmq.password", "autohub123"
        ));
        return response;
    }
}
