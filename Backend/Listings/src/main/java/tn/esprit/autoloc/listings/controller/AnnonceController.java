package tn.esprit.autoloc.listings.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.enums.Etat;
import tn.esprit.autoloc.listings.service.AnnonceService;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class AnnonceController {

    private final AnnonceService service;

    @GetMapping
    public Page<Annonce> search(@RequestParam(required = false) String categorie,
                                @RequestParam(required = false) Etat etat,
                                @RequestParam(required = false) BigDecimal prixMax,
                                @RequestParam(required = false) String ville,
                                @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "10") int size) {
        return service.search(categorie, etat, prixMax, ville, PageRequest.of(page, size));
    }

    @GetMapping("/{id}")
    public Annonce getOne(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    public ResponseEntity<Annonce> create(@Valid @RequestBody Annonce a) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(a));
    }

    @PutMapping("/{id}")
    public Annonce update(@PathVariable Long id, @Valid @RequestBody Annonce a) {
        return service.update(id, a);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
