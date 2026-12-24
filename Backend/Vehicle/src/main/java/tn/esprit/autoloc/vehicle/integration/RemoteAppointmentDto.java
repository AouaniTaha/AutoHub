package tn.esprit.autoloc.vehicle.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RemoteAppointmentDto(String id, String customerId, Long vehicleId, String garageId,
                                    String garageOwnerId, Long serviceId, String serviceName,
                                    Double price, Long mechanicId, String mechanicUserId,
                                    String startAt, String endAt, String status,
                                    Boolean vehicleVerified, String cancelReason,
                                    Integer rescheduleCount, Long version,
                                    VehicleSnapshot vehicleSnapshot) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record VehicleSnapshot(String brand, String model, Integer vehicleYear) {
    }
}
