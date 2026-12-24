package tn.esprit.autoloc.vehicle.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CompatiblePartDto(Long id, String titre, String categorie, String etat,
                                String type, BigDecimal prix, Integer stock,
                                Integer stockReserve) {
}
