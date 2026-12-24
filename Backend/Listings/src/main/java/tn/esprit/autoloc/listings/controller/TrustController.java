package tn.esprit.autoloc.listings.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.listings.dto.TrustReport;
import tn.esprit.autoloc.listings.service.TrustScoreService;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class TrustController {

    private final TrustScoreService service;

    // S4 : score de confiance d'une annonce (Listings -> User + Order)
    @GetMapping("/{id}/trust")
    public TrustReport trust(@PathVariable Long id) {
        return service.evaluate(id);
    }
}
