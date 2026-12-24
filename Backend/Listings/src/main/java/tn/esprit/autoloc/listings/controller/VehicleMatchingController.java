package tn.esprit.autoloc.listings.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.listings.dto.VehiclePartMatch;
import tn.esprit.autoloc.listings.service.VehicleMatchingService;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class VehicleMatchingController {

    private final VehicleMatchingService service;

    // S2 : pieces compatibles avec un vehicule (Listings -> Vehicle), classees par pertinence
    @GetMapping("/for-vehicle/{vehicleId}")
    public Page<VehiclePartMatch> forVehicle(@PathVariable String vehicleId,
                                             @RequestParam(required = false) String categorie,
                                             @RequestParam(required = false) String ville,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return service.findForVehicle(vehicleId, categorie, ville, PageRequest.of(page, size));
    }
}
