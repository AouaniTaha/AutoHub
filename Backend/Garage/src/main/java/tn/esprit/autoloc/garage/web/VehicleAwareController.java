package tn.esprit.autoloc.garage.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.service.VehicleService;
import tn.esprit.autoloc.garage.web.dto.EligibilityResponse;
import tn.esprit.autoloc.garage.web.dto.Recommendation;

import java.util.List;
import java.util.UUID;

/** Vehicle-aware endpoints. Vehicle data is read live, never stored in Garage. */
@RestController
@RequestMapping("/api")
public class VehicleAwareController {

    private final GarageRepository garageRepository;
    private final VehicleService vehicleService;

    public VehicleAwareController(GarageRepository garageRepository, VehicleService vehicleService) {
        this.garageRepository = garageRepository;
        this.vehicleService = vehicleService;
    }

    @GetMapping("/garages/{garageId}/service-eligibility")
    public ResponseEntity<EligibilityResponse> eligibility(@PathVariable UUID garageId,
                                                           @RequestParam long vehicleId) {
        return garageRepository.findById(garageId)
                .map(g -> ResponseEntity.ok(vehicleService.eligibility(g, vehicleId)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/garages/{garageId}/service-recommendations")
    public ResponseEntity<List<Recommendation>> recommendations(@PathVariable UUID garageId,
                                                                @RequestParam long vehicleId,
                                                                @RequestParam(defaultValue = "5") int limit) {
        return garageRepository.findById(garageId)
                .map(g -> ResponseEntity.ok(vehicleService.recommendations(g, vehicleId, limit)))
                .orElse(ResponseEntity.notFound().build());
    }
}
