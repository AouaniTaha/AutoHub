package tn.esprit.autoloc.appointement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleInfoDto {
    private Long id;
    private int mileageKm;
    private String brand;
    private String model;
    private Integer year;
}
