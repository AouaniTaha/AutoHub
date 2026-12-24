package tn.esprit.autoloc.appointement.model;

import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleSnapshot {

    private String brand;
    private String model;
    private int vehicleYear;
}
