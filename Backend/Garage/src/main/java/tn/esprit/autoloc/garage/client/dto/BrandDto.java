package tn.esprit.autoloc.garage.client.dto;

/** Mirrors the live VEHICLES payload for GET /api/brands/{id}. */
public record BrandDto(
        Long id,
        String name,
        String country,
        String description) {
}
