package tn.esprit.autoloc.garage.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.autoloc.garage.domain.PartsOrder;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.PartsOrderRepository;
import tn.esprit.autoloc.garage.service.PartsOrderService;
import tn.esprit.autoloc.garage.web.dto.PartsOrderResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Two-service synchronous endpoints: Vehicle (brand check) then Order (purchase). */
@RestController
@RequestMapping("/api")
public class PartsOrderController {

    private final GarageRepository garageRepository;
    private final PartsOrderRepository partsOrderRepository;
    private final PartsOrderService partsOrderService;

    public PartsOrderController(GarageRepository garageRepository,
                                PartsOrderRepository partsOrderRepository,
                                PartsOrderService partsOrderService) {
        this.garageRepository = garageRepository;
        this.partsOrderRepository = partsOrderRepository;
        this.partsOrderService = partsOrderService;
    }

    public record OrderPartRequest(UUID buyerId, Long listingId, String title, UUID sellerId,
                                   BigDecimal unitPrice, Integer quantity) {
    }

    @PostMapping("/garages/{garageId}/parts-orders")
    public ResponseEntity<PartsOrderResult> orderPart(@PathVariable UUID garageId,
                                                      @RequestParam long vehicleId,
                                                      @RequestBody OrderPartRequest request) {
        return ResponseEntity.ok(partsOrderService.orderPart(
                garageId, vehicleId, request.buyerId(),
                request.listingId(), request.title(), request.sellerId(),
                request.unitPrice(), request.quantity() == null ? 1 : request.quantity()));
    }

    @GetMapping("/garages/{garageId}/parts-orders")
    public ResponseEntity<List<PartsOrder>> list(@PathVariable UUID garageId) {
        return garageRepository.findById(garageId)
                .map(g -> ResponseEntity.ok(partsOrderRepository.findByGarageIdOrderByCreatedAtDesc(garageId)))
                .orElse(ResponseEntity.notFound().build());
    }
}
