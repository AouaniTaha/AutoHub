package tn.esprit.autoloc.garage.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.garage.config.RabbitConfig;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Records a domain event in the outbox inside the caller's transaction.
 * {@link OutboxRelay} publishes it afterwards; publishing here would send an
 * event for a transaction that may still roll back.
 */
@Service
public class OutboxWriter {

    private final OutboxRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxWriter(OutboxRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UUID append(String routingKey, String eventType, Map<String, Object> payload) {
        UUID eventId = UUID.randomUUID();
        try {
            EventEnvelope envelope = new EventEnvelope(eventId, eventType, Instant.now(), 1, payload);
            OutboxMessage message = new OutboxMessage(eventId, routingKey, eventType,
                    objectMapper.writeValueAsString(envelope), Instant.now());
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken jwtAuth) {
                message.setAuthToken(jwtAuth.getToken().getTokenValue());
            }
            repository.save(message);
        } catch (Exception e) {
            throw new IllegalStateException("Could not serialize event " + eventType, e);
        }
        return eventId;
    }

    /** Convenience for features that have no surrounding transaction. */
    @Transactional
    public UUID appendStandalone(String routingKey, String eventType, Map<String, Object> payload) {
        return append(routingKey, eventType, payload);
    }
}
