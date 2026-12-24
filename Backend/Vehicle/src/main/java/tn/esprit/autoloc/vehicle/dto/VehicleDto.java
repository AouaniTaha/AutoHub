package tn.esprit.autoloc.vehicle.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import tn.esprit.autoloc.vehicle.entity.VehicleStatus;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VehicleDto {

    private Long id;

    @NotBlank(message = "VIN is required")
    @Size(max = 50, message = "VIN must not exceed 50 characters")
    private String vin;

    @NotBlank(message = "License plate is required")
    @Size(max = 20, message = "License plate must not exceed 20 characters")
    private String licensePlate;

    @NotNull(message = "Mileage is required")
    @Positive(message = "Mileage must be positive")
    private Integer mileage;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.01", message = "Price must be greater than 0")
    private BigDecimal price;

    @Size(max = 20, message = "Color must not exceed 20 characters")
    private String color;

    @Size(max = 20, message = "Status must not exceed 20 characters")
    private String status;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private Boolean available;

    private Long ownerId;

    private String ownerUuid;

    private VehicleStatus vehicleStatus;

    private Long reservedBy;

    private String reservedByUuid;

    private LocalDateTime reservationExpiresAt;

    private String inspectionStatus;

    private Long inspectionAppointmentId;

    private LocalDateTime soldAt;

    @NotNull(message = "Model ID is required")
    private Long modelId;
}
