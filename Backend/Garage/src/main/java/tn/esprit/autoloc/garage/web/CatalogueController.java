package tn.esprit.autoloc.garage.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.autoloc.garage.client.dto.ListingDto;
import tn.esprit.autoloc.garage.service.CatalogueOrderService;
import tn.esprit.autoloc.garage.web.dto.PartsOrderResult;

import java.util.List;
import java.util.UUID;

/** Listings-based endpoints: catalogue lookup plus catalogue-backed ordering. */
@RestController
@RequestMapping("/api")
public class CatalogueController {

    private final CatalogueOrderService catalogueOrderService;

    public CatalogueController(CatalogueOrderService catalogueOrderService) {
        this.catalogueOrderService = catalogueOrderService;
    }

    public record CatalogueOrderRequest(UUID buyerId, Long listingId, Integer quantity, UUID sellerId,
                                        String paymentMethod) {
    }

    @GetMapping("/garages/{garageId}/catalogue")
    public ResponseEntity<List<ListingDto>> catalogue(@PathVariable UUID garageId,
                                                      @RequestParam long vehicleId,
                                                      @RequestParam(required = false) String categorie) {
        return ResponseEntity.ok(catalogueOrderService.catalogueFor(garageId, vehicleId, categorie));
    }

    @PostMapping("/garages/{garageId}/catalogue/orders")
    public ResponseEntity<PartsOrderResult> order(@PathVariable UUID garageId,
                                                  @RequestParam long vehicleId,
                                                  @RequestBody CatalogueOrderRequest request) {
        if (request.listingId() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(catalogueOrderService.orderFromCatalogue(
                garageId, vehicleId, request.buyerId(), request.listingId(),
                request.quantity() == null ? 1 : request.quantity(), request.sellerId(),
                request.paymentMethod()));
    }
}
