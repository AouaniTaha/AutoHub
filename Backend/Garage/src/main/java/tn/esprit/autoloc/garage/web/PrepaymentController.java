package tn.esprit.autoloc.garage.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.autoloc.garage.service.PrepaymentService;
import tn.esprit.autoloc.garage.web.dto.PrepaymentResult;

import java.util.UUID;

/** Two-service synchronous endpoint: Vehicle (brand) then Payment (charge). */
@RestController
@RequestMapping("/api")
public class PrepaymentController {

    private final PrepaymentService prepaymentService;

    public PrepaymentController(PrepaymentService prepaymentService) {
        this.prepaymentService = prepaymentService;
    }

    public record PrepayRequest(UUID buyerId, String method, boolean simulateFailure, Long listingId) {
    }

    @PostMapping("/garages/{garageId}/services/{serviceId}/prepay")
    public ResponseEntity<PrepaymentResult> prepay(@PathVariable UUID garageId,
                                                   @PathVariable UUID serviceId,
                                                   @RequestParam long vehicleId,
                                                   @RequestBody PrepayRequest request) {
        return ResponseEntity.ok(prepaymentService.prepay(garageId, serviceId, vehicleId,
                request.buyerId(), request.method(), request.simulateFailure(), request.listingId()));
    }
}
