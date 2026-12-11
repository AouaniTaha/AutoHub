package tn.esprit.autoloc.garage.client.dto;

/** Mirrors the live VEHICLES payload for GET /api/models/{id}. */
public record ModelDto(
        Long id,
        String name,
        String year,
        String fuelType,
        String transmission,
        Integer engineCapacity,
        Long brandId) {
}
