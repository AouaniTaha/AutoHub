package tn.esprit.autoloc.vehicle.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "appointment", contextId = "garageRecommendationsClient")
public interface GarageClient {

    @GetMapping("/api/appointments/recommendations")
    RecommendationsResponse getRecommendations(@RequestParam("vehicleId") Long vehicleId,
                                               @RequestParam(value = "forceVehicleDown", required = false) Boolean forceVehicleDown);
}
