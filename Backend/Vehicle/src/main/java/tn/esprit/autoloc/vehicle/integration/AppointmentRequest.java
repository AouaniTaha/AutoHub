package tn.esprit.autoloc.vehicle.integration;

public record AppointmentRequest(String customerId, Long vehicleId, String garageId,
                                  Long serviceId, String serviceName, Double price,
                                  Long mechanicId, String mechanicUserId, String startAt,
                                  String endAt, Boolean vehicleVerified,
                                  VehicleSnapshot vehicleSnapshot) {

    public record VehicleSnapshot(String brand, String model, Integer vehicleYear) {
    }
}
