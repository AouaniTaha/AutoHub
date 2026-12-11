package tn.esprit.autoloc.garage.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * Mapping between a Garage {@link UUID} and the {@code Long} identifier another
 * service uses for the same concept.
 *
 * <p>This exists because APPOINTMENT was written against {@code Long} garage,
 * service and mechanic ids while Garage uses {@code UUID}. It is an anti-corruption
 * layer, not a shared key: if both sides ever agree on one identifier type this
 * table disappears.
 */
@Entity
@Table(name = "external_refs", uniqueConstraints = {
        @UniqueConstraint(name = "uk_external_ref_local", columnNames = {"kind", "local_id"}),
        @UniqueConstraint(name = "uk_external_ref_remote", columnNames = {"kind", "remote_id"})
})
public class ExternalRef {

    public enum Kind { GARAGE, SERVICE, MECHANIC }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Kind kind;

    @Column(name = "local_id", nullable = false)
    private UUID localId;

    @Column(name = "remote_id", nullable = false)
    private Long remoteId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Kind getKind() { return kind; }
    public void setKind(Kind kind) { this.kind = kind; }
    public UUID getLocalId() { return localId; }
    public void setLocalId(UUID localId) { this.localId = localId; }
    public Long getRemoteId() { return remoteId; }
    public void setRemoteId(Long remoteId) { this.remoteId = remoteId; }
    public Instant getCreatedAt() { return createdAt; }
}
