package tn.esprit.autoloc.garage.web.dto;

import java.util.Map;

/** Garage-level rollup built from appointment events. */
public record ActivitySummary(
        String garageId,
        long completed,
        long cancelled,
        long total,
        double completionRate,
        Map<String, Long> completedByServiceType) {
}
