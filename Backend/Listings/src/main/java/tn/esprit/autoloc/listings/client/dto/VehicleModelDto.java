package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VehicleModelDto(
        Long id,
        String name,
        String year,
        Long brandId,
        @JsonAlias("brand") String brandName) {
}
