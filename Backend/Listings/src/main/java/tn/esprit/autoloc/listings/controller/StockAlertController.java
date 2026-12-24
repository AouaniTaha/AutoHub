package tn.esprit.autoloc.listings.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.listings.dto.StockAlertRequest;
import tn.esprit.autoloc.listings.dto.StockAlertResponse;
import tn.esprit.autoloc.listings.service.StockAlertService;

@RestController
@RequestMapping("/api/listings/{annonceId}/stock-alerts")
@RequiredArgsConstructor
public class StockAlertController {

    private final StockAlertService service;

    // A3 : "previenez-moi quand cette piece est de nouveau disponible"
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StockAlertResponse subscribe(@PathVariable Long annonceId, @Valid @RequestBody StockAlertRequest req) {
        return service.subscribe(annonceId, req.buyerId());
    }

    @DeleteMapping("/{buyerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@PathVariable Long annonceId, @PathVariable String buyerId) {
        service.unsubscribe(annonceId, buyerId);
    }
}
