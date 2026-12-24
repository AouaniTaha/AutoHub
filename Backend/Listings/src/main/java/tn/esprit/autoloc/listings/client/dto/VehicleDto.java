package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Reponse du microservice Vehicle.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record VehicleDto(
        String id,
        @JsonAlias("brand") String marque,
        @JsonAlias("model") String modele,
        @JsonAlias("year") Integer annee,
        @JsonAlias({"userId", "ownerUuid"}) String ownerId,
        Long modelId) {

    public VehicleDto(String id, String marque, String modele, Integer annee, String ownerId) {
        this(id, marque, modele, annee, ownerId, null);
    }
}
