package tn.esprit.autoloc.vehicle.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AvailableGarageSlotDto(String garageId, String serviceId, String serviceName,
                                     Double price, Long mechanicId, String startAt,
                                     String endAt, Boolean sameMechanic) {
}
