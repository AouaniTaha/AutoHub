package tn.esprit.rabbitmq.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.qpid.server.SystemLauncher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;

@Component
public class EmbeddedAmqpBrokerConfig {

    private static final Logger log = LoggerFactory.getLogger(EmbeddedAmqpBrokerConfig.class);

    @Value("${broker.amqp.port:5672}")
    private int amqpPort;

    @Value("${broker.amqp.host:100.77.144.36}")
    private String brokerHost;

    private final SystemLauncher systemLauncher = new SystemLauncher();
    private volatile boolean running = false;

    @PostConstruct
    public void startBroker() throws Exception {
        URL configUrl = getClass().getClassLoader().getResource("qpid-config.json");
        if (configUrl == null) {
            throw new IllegalStateException("qpid-config.json not found on classpath");
        }

        Map<String, Object> attributes = new HashMap<>();
        attributes.put("type", "Memory");
        attributes.put("initialConfigurationLocation", configUrl.toExternalForm());
        attributes.put("startupLoggedToSystemOut", false);

        Map<String, String> context = new HashMap<>();
        context.put("qpid.amqp_port", String.valueOf(amqpPort));
        attributes.put("context", context);

        systemLauncher.startup(attributes);
        running = true;

        log.info("==================================================================");
        log.info("AutoHub RabbitMQ (AMQP 0-9-1) Broker STARTED!");
        log.info("  AMQP Endpoint : {}:{} (listening on 0.0.0.0:{})", brokerHost, amqpPort, amqpPort);
        log.info("  Credentials   : autohub / autohub123  (or guest / guest)");
        log.info("  Virtual Host  : /");
        log.info("==================================================================");
    }

    @PreDestroy
    public void stopBroker() {
        if (running) {
            log.info("Stopping AutoHub RabbitMQ Broker...");
            systemLauncher.shutdown();
            running = false;
        }
    }

    public boolean isRunning() {
        return running;
    }

    public int getAmqpPort() {
        return amqpPort;
    }

    public String getBrokerHost() {
        return brokerHost;
    }
}
