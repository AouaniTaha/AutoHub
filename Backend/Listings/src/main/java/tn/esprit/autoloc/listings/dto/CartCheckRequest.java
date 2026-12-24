package tn.esprit.autoloc.listings.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

// Corps de POST /api/listings/cart-check
public record CartCheckRequest(
        @NotBlank String buyerId,
        @NotBlank String vehicleId,
        @NotEmpty List<@Valid @NotNull Item> items) {

    public record Item(@NotNull Long annonceId, @Min(1) int quantite) {
    }
}
