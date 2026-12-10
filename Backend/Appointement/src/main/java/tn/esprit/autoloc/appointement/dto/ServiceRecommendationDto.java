package tn.esprit.autoloc.appointement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceRecommendationDto {
    private String serviceType;
    private String serviceName;
    private String urgency;
    private String reason;
    private Long suggestedGarageId;
    private Long suggestedServiceId;
    private BigDecimal price;
}
