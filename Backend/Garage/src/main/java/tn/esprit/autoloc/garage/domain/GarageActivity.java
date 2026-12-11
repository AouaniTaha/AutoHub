package tn.esprit.autoloc.garage.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Append-only record of an appointment outcome that belongs to a garage.
 * Written by the event consumer, never by a request thread.
 */
@Entity
@Table(name = "garage_activity")
public class GarageActivity {

    public enum Kind { COMPLETED, CANCELLED }

    @Id
    private UUID id;

    /** Source event id; also the de-duplication key. */
    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "garage_id")
    private UUID garageId;

    @Column(name = "mechanic_id")
    private UUID mechanicId;

    @Column(name = "appointment_id")
    private UUID appointmentId;

    @Column(name = "service_type_code", length = 64)
    private String serviceTypeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 20)
    private Kind kind;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    public GarageActivity() {
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getEventId() { return eventId; }
    public void setEventId(UUID eventId) { this.eventId = eventId; }
    public UUID getGarageId() { return garageId; }
    public void setGarageId(UUID garageId) { this.garageId = garageId; }
    public UUID getMechanicId() { return mechanicId; }
    public void setMechanicId(UUID mechanicId) { this.mechanicId = mechanicId; }
    public UUID getAppointmentId() { return appointmentId; }
    public void setAppointmentId(UUID appointmentId) { this.appointmentId = appointmentId; }
    public String getServiceTypeCode() { return serviceTypeCode; }
    public void setServiceTypeCode(String serviceTypeCode) { this.serviceTypeCode = serviceTypeCode; }
    public Kind getKind() { return kind; }
    public void setKind(Kind kind) { this.kind = kind; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
