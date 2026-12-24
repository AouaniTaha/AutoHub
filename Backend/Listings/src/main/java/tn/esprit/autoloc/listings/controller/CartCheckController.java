package tn.esprit.autoloc.listings.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.listings.dto.CartCheckRequest;
import tn.esprit.autoloc.listings.dto.CartCheckResponse;
import tn.esprit.autoloc.listings.service.CartCheckService;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class CartCheckController {

    private final CartCheckService service;

    // S3 : verification d'un panier (Listings -> User + Vehicle + Order). Lecture seule.
    @PostMapping("/cart-check")
    public CartCheckResponse check(@Valid @RequestBody CartCheckRequest req) {
        return service.check(req);
    }
}
