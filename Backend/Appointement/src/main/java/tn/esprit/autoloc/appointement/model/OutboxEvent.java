package tn.esprit.autoloc.appointement.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID eventId;

    private String type;
    private UUID aggregateId;

    @Column(columnDefinition = "TEXT")
    private String payload;

    private OffsetDateTime sentAt;
}
