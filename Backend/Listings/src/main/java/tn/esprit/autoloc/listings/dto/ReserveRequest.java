package tn.esprit.autoloc.listings.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

// Corps de POST /api/listings/{id}/reserve (appele par Order)
public record ReserveRequest(
        @NotBlank String orderId,
        @Min(1) int quantite) {
}
