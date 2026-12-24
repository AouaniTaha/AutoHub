package tn.esprit.autoloc.appointement.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import tn.esprit.autoloc.appointement.model.VehicleSnapshot;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class AppointmentRequest {

    @NotNull(message = "customerId est obligatoire")
    private UUID customerId;

    @NotNull(message = "vehicleId est obligatoire")
    private Long vehicleId;

    @NotNull(message = "garageId est obligatoire")
    private Long garageId;

    private UUID garageOwnerId;
    private Long serviceId;
    private String serviceName;
    private BigDecimal price;
    private Long mechanicId;
    private UUID mechanicUserId;

    @NotNull(message = "startAt est obligatoire")
    private OffsetDateTime startAt;

    private OffsetDateTime endAt;
    private boolean vehicleVerified;
    private VehicleSnapshot vehicleSnapshot;
}
