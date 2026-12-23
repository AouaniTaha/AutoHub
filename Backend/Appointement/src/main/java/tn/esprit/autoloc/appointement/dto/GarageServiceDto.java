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
public class GarageServiceDto {
    private Long garageId;
    private Long serviceId;
    private String name;
    private String type;
    private BigDecimal price;
    private Integer durationMin;
}
