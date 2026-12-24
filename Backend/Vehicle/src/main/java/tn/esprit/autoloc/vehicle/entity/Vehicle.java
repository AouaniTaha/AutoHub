package tn.esprit.autoloc.vehicle.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "vehicles")
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(exclude = "model")
@ToString(exclude = "model")
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String vin;

    @Column(nullable = false, length = 20)
    private String licensePlate;

    @Column(nullable = false)
    private Integer mileage;

    @Column(nullable = false)
    private BigDecimal price;

    @Column(length = 20)
    private String color;

    @Column(length = 20)
    private String status;

    @Column(length = 500)
    private String description;

    @Column(name = "is_available")
    private Boolean available = true;

    @Column(name = "owner_id")
    private Long ownerId;

    @Column(name = "owner_uuid")
    private String ownerUuid;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_status", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'DRAFT'")
    private VehicleStatus vehicleStatus = VehicleStatus.DRAFT;

    @Column(name = "reserved_by")
    private Long reservedBy;

    @Column(name = "reserved_by_uuid")
    private String reservedByUuid;

    @Column(name = "reservation_order_id")
    private Long reservationOrderId;

    @Column(name = "reservation_expires_at")
    private LocalDateTime reservationExpiresAt;

    @Column(name = "inspection_status", length = 30)
    private String inspectionStatus;

    @Column(name = "inspection_appointment_id")
    private Long inspectionAppointmentId;

    @Column(name = "sold_at")
    private LocalDateTime soldAt;

    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private Long version;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "model_id", nullable = false)
    private Model model;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (vehicleStatus == null) {
            vehicleStatus = VehicleStatus.DRAFT;
        }
        if (version == null) {
            version = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
