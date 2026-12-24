package tn.esprit.autoloc.vehicle.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RemoteUserDto(Long id, String uuid, String firstName, String lastName, String email,
                            String phone, String address) {
}
