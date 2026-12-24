package tn.esprit.autoloc.vehicle.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RecommendationsResponse(Long vehicleId, Boolean vehicleVerified, String message,
                                     Integer mileageKm, List<ServiceRecommendationDto> recommendations) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ServiceRecommendationDto(String serviceType, String serviceName, String urgency,
                                           String reason, Long suggestedGarageId,
                                           Long suggestedServiceId, Double price) {
    }
}
