package tn.esprit.autoloc.garage.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.autoloc.garage.domain.GarageActivity;
import tn.esprit.autoloc.garage.messaging.CatalogPublisher;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.service.GarageActivityService;
import tn.esprit.autoloc.garage.web.dto.ActivitySummary;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Endpoints fed by the asynchronous pipeline. */
@RestController
@RequestMapping("/api")
public class GarageAsyncController {

    private final GarageRepository garageRepository;
    private final GarageActivityService activityService;
    private final CatalogPublisher catalogPublisher;

    public GarageAsyncController(GarageRepository garageRepository,
                                 GarageActivityService activityService,
                                 CatalogPublisher catalogPublisher) {
        this.garageRepository = garageRepository;
        this.activityService = activityService;
        this.catalogPublisher = catalogPublisher;
    }

    @GetMapping("/garages/{garageId}/activity")
    public ResponseEntity<List<GarageActivity>> activity(@PathVariable UUID garageId) {
        return garageRepository.findById(garageId)
                .map(g -> ResponseEntity.ok(activityService.history(garageId)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/garages/{garageId}/activity/summary")
    public ResponseEntity<ActivitySummary> summary(@PathVariable UUID garageId) {
        return garageRepository.findById(garageId)
                .map(g -> ResponseEntity.ok(activityService.summary(garageId)))
                .orElse(ResponseEntity.notFound().build());
    }

    public record PriceChange(BigDecimal prix, Integer dureeMin) {
    }

    @PatchMapping("/garages/{garageId}/services/{serviceId}/price")
    public ResponseEntity<?> changePrice(@PathVariable UUID garageId,
                                         @PathVariable UUID serviceId,
                                         @RequestBody PriceChange change) {
        if (change.prix() == null || change.prix().signum() <= 0) {
            return ResponseEntity.badRequest().body("prix doit être strictement positif");
        }
        return ResponseEntity.ok(catalogPublisher.updatePrice(garageId, serviceId, change.prix(), change.dureeMin()));
    }
}
