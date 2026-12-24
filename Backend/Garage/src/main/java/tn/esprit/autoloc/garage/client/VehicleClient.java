package tn.esprit.autoloc.garage.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;

/**
 * Synchronous contract with the VEHICLES microservice, resolved through Eureka.
 * The path prefix is part of the service's own API, not of the discovery name.
 */
@FeignClient(name = "VEHICLES", path = "/api", url = "${garage.vehicle.url:}")
public interface VehicleClient {

    @GetMapping("/vehicles/{id}")
    VehicleDto vehicle(@PathVariable("id") long id);

    @GetMapping("/models/{id}")
    ModelDto model(@PathVariable("id") long id);

    @GetMapping("/brands/{id}")
    BrandDto brand(@PathVariable("id") long id);
}
