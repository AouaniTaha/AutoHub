package tn.esprit.autoloc.listings.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.listings.dto.BuyerOrdersSummaryResponse;
import tn.esprit.autoloc.listings.dto.ReservationResponse;
import tn.esprit.autoloc.listings.dto.ReserveRequest;
import tn.esprit.autoloc.listings.dto.UpdateQuantiteRequest;
import tn.esprit.autoloc.listings.enums.StatutReservation;
import tn.esprit.autoloc.listings.service.BuyerOrdersSummaryService;
import tn.esprit.autoloc.listings.service.ReservationService;

@RestController
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService service;
    private final BuyerOrdersSummaryService buyerOrdersSummaryService;

    // Appele par Order (Feign) : 200 (creation ou rejeu), 404, 409
    @PostMapping("/api/listings/{id}/reserve")
    public ReservationResponse reserve(@PathVariable Long id, @Valid @RequestBody ReserveRequest req) {
        return service.reserve(id, req);
    }

    @GetMapping("/api/reservations")
    public Page<ReservationResponse> search(@RequestParam(required = false) String orderId,
                                            @RequestParam(required = false) Long annonceId,
                                            @RequestParam(required = false) StatutReservation statut,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return service.search(orderId, annonceId, statut, PageRequest.of(page, size));
    }

    @GetMapping("/api/reservations/{id}")
    public ReservationResponse getOne(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/api/reservations/by-order/{orderId}")
    public ReservationResponse getByOrder(@PathVariable String orderId) {
        return service.findByOrderId(orderId);
    }

    @GetMapping("/api/reservations/buyer/{buyerId}/summary")
    public BuyerOrdersSummaryResponse buyerSummary(@PathVariable String buyerId) {
        return buyerOrdersSummaryService.summarize(buyerId);
    }

    @PutMapping("/api/reservations/{id}")
    public ReservationResponse updateQuantite(@PathVariable Long id,
                                              @Valid @RequestBody UpdateQuantiteRequest req) {
        return service.updateQuantite(id, req);
    }

    @PatchMapping("/api/reservations/{id}/confirm")
    public ReservationResponse confirm(@PathVariable Long id) {
        return service.confirm(id);
    }

    @PatchMapping("/api/reservations/{id}/release")
    public ReservationResponse release(@PathVariable Long id) {
        return service.release(id);
    }

    @DeleteMapping("/api/reservations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
