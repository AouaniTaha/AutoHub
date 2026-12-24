package tn.esprit.autoloc.garage.web.dto;

import java.util.List;

/**
 * Answer to "can this garage service this vehicle?".
 * {@code degraded} is true when the Vehicle service could not be reached and
 * the compatibility verdict is therefore unavailable rather than negative.
 */
public record EligibilityResponse(
        String garageId,
        long vehicleId,
        String brand,
        String model,
        boolean compatible,
        List<String> requiredServiceTypes,
        List<String> qualifiedServiceTypes,
        List<String> missingServiceTypes,
        boolean degraded) {
}
