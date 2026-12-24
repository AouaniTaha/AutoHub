package tn.esprit.autoloc.order.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;

/**
 * Journalise clairement les evenements de demarrage, disponibilite et arret gracieux
 * pour verifier facilement le self-healing / failover en production ou en demonstration.
 */
@Component
@Slf4j
public class LifecycleLogger {

    @Value("${server.port:8086}")
    private String serverPort;

    @Value("${spring.application.name:ORDER}")
    private String appName;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        String pid = ManagementFactory.getRuntimeMXBean().getName();
        log.info("[LIFECYCLE] {} instance READY on port {} (runtime={}) — probes: /actuator/health/liveness & /actuator/health/readiness",
                appName, serverPort, pid);
    }

    @EventListener(ContextClosedEvent.class)
    public void onApplicationShutdown() {
        String pid = ManagementFactory.getRuntimeMXBean().getName();
        log.warn("[LIFECYCLE] {} instance SHUTTING DOWN gracefully on port {} (runtime={}) — releasing port & draining requests...",
                appName, serverPort, pid);
    }
}
