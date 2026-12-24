package tn.esprit.autoloc.vehicle.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "listings")
public interface ListingsClient {

    @GetMapping("/api/listings/compatible")
    List<CompatiblePartDto> findCompatibleParts(@RequestParam("marque") String marque,
                                                @RequestParam("modele") String modele,
                                                @RequestParam("annee") Integer annee);
}
