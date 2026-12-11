package tn.esprit.autoloc.garage.client.dto;

/** Mirrors the live VEHICLES payload for GET /api/vehicles/{id}. */
public record VehicleDto(
        Long id,
        String vin,
        String licensePlate,
        Integer mileage,
        java.math.BigDecimal price,
        String color,
        String status,
        String description,
        Boolean available,
        Long modelId) {
}
