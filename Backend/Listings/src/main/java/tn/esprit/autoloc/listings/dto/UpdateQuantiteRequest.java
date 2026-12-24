package tn.esprit.autoloc.listings.dto;

import jakarta.validation.constraints.Min;

// Corps de PUT /api/reservations/{id}
public record UpdateQuantiteRequest(@Min(1) int quantite) {
}
