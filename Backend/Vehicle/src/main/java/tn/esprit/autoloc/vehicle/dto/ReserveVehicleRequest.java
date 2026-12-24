package tn.esprit.autoloc.vehicle.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ReserveVehicleRequest(
        @NotNull Long buyerId,
        @NotNull @Positive BigDecimal depositAmount) {
}
