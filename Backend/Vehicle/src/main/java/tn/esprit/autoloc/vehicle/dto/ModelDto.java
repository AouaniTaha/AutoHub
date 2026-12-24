package tn.esprit.autoloc.vehicle.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ModelDto {

    private Long id;

    @NotBlank(message = "Model name is required")
    @Size(max = 100, message = "Model name must not exceed 100 characters")
    private String name;

    @Size(max = 50, message = "Year must not exceed 50 characters")
    private String year;

    @Size(max = 20, message = "Fuel type must not exceed 20 characters")
    private String fuelType;

    @Size(max = 20, message = "Transmission must not exceed 20 characters")
    private String transmission;

    private Integer engineCapacity;

    @NotNull(message = "Brand ID is required")
    private Long brandId;
}
