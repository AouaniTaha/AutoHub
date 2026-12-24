package tn.esprit.autoloc.listings.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.autoloc.listings.client.dto.VehicleBrandDto;
import tn.esprit.autoloc.listings.client.dto.VehicleDto;
import tn.esprit.autoloc.listings.client.dto.VehicleModelDto;

// Le nom Eureka est dans application.properties : listings.remote.vehicle-service
@FeignClient(name = "${listings.remote.vehicle-service}", contextId = "vehicleClient")
public interface VehicleClient {

    @GetMapping("/api/vehicles/{id}")
    VehicleDto getById(@PathVariable("id") String id);

    @GetMapping("/api/models/{id}")
    VehicleModelDto getModelById(@PathVariable("id") Long id);

    @GetMapping("/api/brands/{id}")
    VehicleBrandDto getBrandById(@PathVariable("id") Long id);
}
