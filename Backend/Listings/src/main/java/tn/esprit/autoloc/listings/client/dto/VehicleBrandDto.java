package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VehicleBrandDto(
        Long id,
        @JsonAlias({"brandName", "marque"}) String name) {
}
