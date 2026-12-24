package tn.esprit.autoloc.garage.web.dto;

import java.math.BigDecimal;

/** A service the garage offers that the vehicle's mileage makes due. */
public record Recommendation(
        String serviceTypeCode,
        String nom,
        BigDecimal prix,
        Integer dureeMin,
        String reason,
        boolean degraded) {
}
