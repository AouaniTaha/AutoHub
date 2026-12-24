package tn.esprit.autoloc.appointement.client.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.autoloc.appointement.dto.MaintenanceRecordDto;
import tn.esprit.autoloc.appointement.dto.VehicleInfoDto;

import java.util.List;

/**
 * Client OpenFeign vers le microservice VEHICLE (résolu via Eureka).
 * L'URL directe peut être surchargée via autohub.clients.vehicle.url (ex. tests locaux).
 */
@FeignClient(
        name = "${autohub.clients.vehicle.service-id:VEHICLE}",
        url = "${autohub.clients.vehicle.url:}",
        path = "/api"
)
public interface VehicleFeignClient {

    @GetMapping("/vehicles/{vehicleId}")
    VehicleInfoDto getVehicle(@PathVariable("vehicleId") Long vehicleId);

    @GetMapping("/vehicles/{vehicleId}/maintenance-records")
    List<MaintenanceRecordDto> getMaintenanceRecords(@PathVariable("vehicleId") Long vehicleId);
}
