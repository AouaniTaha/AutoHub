package tn.esprit.autoloc.appointement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationsResponse {
    private Long vehicleId;
    private boolean vehicleVerified;
    private String message;
    private Integer mileageKm;

    @Builder.Default
    private List<ServiceRecommendationDto> recommendations = new ArrayList<>();
}
