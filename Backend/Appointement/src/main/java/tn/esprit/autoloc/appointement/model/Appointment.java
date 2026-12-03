package tn.esprit.autoloc.appointement.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "appointments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID customerId;
    private Long vehicleId;
    private Long garageId;
    private UUID garageOwnerId;
    private Long serviceId;
    private String serviceName;
    private BigDecimal price;
    private Long mechanicId;
    private UUID mechanicUserId;
    private OffsetDateTime startAt;
    private OffsetDateTime endAt;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private AppointmentStatus status = AppointmentStatus.PENDING;

    private boolean vehicleVerified;
    private String cancelReason;

    @Version
    private long version;

    @Embedded
    private VehicleSnapshot vehicleSnapshot;

    @OneToMany(mappedBy = "appointment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AppointmentHistory> histories = new ArrayList<>();

    public void confirm(UUID changedBy) {
        if (this.status != AppointmentStatus.PENDING) {
            throw new IllegalStateException("Seul un rendez-vous PENDING peut être confirmé.");
        }
        this.status = AppointmentStatus.CONFIRMED;
        addHistory(AppointmentStatus.CONFIRMED, changedBy);
    }

    public void cancel(String reason, UUID changedBy) {
        if (this.status == AppointmentStatus.COMPLETED || this.status == AppointmentStatus.CANCELLED) {
            throw new IllegalStateException("Ce rendez-vous ne peut plus être annulé.");
        }
        this.status = AppointmentStatus.CANCELLED;
        this.cancelReason = reason;
        addHistory(AppointmentStatus.CANCELLED, changedBy);
    }

    public void complete(UUID changedBy) {
        if (this.status != AppointmentStatus.CONFIRMED) {
            throw new IllegalStateException("Seul un rendez-vous CONFIRMED peut être terminé.");
        }
        this.status = AppointmentStatus.COMPLETED;
        addHistory(AppointmentStatus.COMPLETED, changedBy);
    }

    public void addHistory(AppointmentStatus newStatus, UUID changedBy) {
        AppointmentHistory entry = AppointmentHistory.builder()
                .appointment(this)
                .status(newStatus)
                .changedBy(changedBy)
                .changedAt(OffsetDateTime.now())
                .build();
        this.histories.add(entry);
    }
}
