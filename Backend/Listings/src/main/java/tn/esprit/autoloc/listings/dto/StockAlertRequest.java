package tn.esprit.autoloc.listings.dto;

import jakarta.validation.constraints.NotBlank;

// Corps de POST /api/listings/{id}/stock-alerts
public record StockAlertRequest(@NotBlank String buyerId) {
}
