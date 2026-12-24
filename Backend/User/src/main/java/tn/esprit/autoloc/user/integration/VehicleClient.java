package tn.esprit.autoloc.user.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "vehicles", fallbackFactory = VehicleClientFallbackFactory.class)
public interface VehicleClient {

    @GetMapping("/api/vehicles/owner/{ownerId}")
    List<RemoteVehicleDto> getVehiclesByOwner(@PathVariable("ownerId") Long ownerId);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RemoteVehicleDto(Long id, String vin, String licensePlate, Integer mileage,
                           java.math.BigDecimal price, String color, String status,
                           Boolean available, Long ownerId, String vehicleStatus,
                           Long reservedBy, java.time.LocalDateTime reservationExpiresAt,
                           String inspectionStatus, java.time.LocalDateTime soldAt) {
    }
}
