package tn.esprit.autoloc.garage.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Transactional outbox: an event is written in the same transaction as the
 * business change, then published by {@link OutboxRelay}. No event can be lost
 * between the database commit and the broker publish.
 */
@Entity
@Table(name = "outbox_messages")
public class OutboxMessage {

    @Id
    private UUID id;

    @Column(name = "routing_key", nullable = false, length = 120)
    private String routingKey;

    @Column(name = "event_type", nullable = false, length = 120)
    private String eventType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    /** Bearer token captured at request time so async Feign calls can propagate it. */
    @Column(name = "auth_token", length = 4000)
    private String authToken;

    public OutboxMessage() {
    }

    public OutboxMessage(UUID id, String routingKey, String eventType, String payload, Instant createdAt) {
        this.id = id;
        this.routingKey = routingKey;
        this.eventType = eventType;
        this.payload = payload;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getRoutingKey() { return routingKey; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
    public String getAuthToken() { return authToken; }
    public void setAuthToken(String authToken) { this.authToken = authToken; }
}
