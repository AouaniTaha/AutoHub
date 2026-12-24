package tn.esprit.autoloc.listings.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.listings.entity.Annonce;
import tn.esprit.autoloc.listings.entity.Compatibilite;
import tn.esprit.autoloc.listings.service.CompatibiliteService;

import java.util.List;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class CompatibiliteController {

    private final CompatibiliteService service;

    // ---- CRUD des compatibilites d'une annonce ----

    @GetMapping("/{annonceId}/compatibilites")
    public List<Compatibilite> list(@PathVariable Long annonceId) {
        return service.findAll(annonceId);
    }

    @GetMapping("/{annonceId}/compatibilites/{id}")
    public Compatibilite getOne(@PathVariable Long annonceId, @PathVariable Long id) {
        return service.findOne(annonceId, id);
    }

    @PostMapping("/{annonceId}/compatibilites")
    public ResponseEntity<Compatibilite> create(@PathVariable Long annonceId,
                                                @Valid @RequestBody Compatibilite c) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(annonceId, c));
    }

    @PutMapping("/{annonceId}/compatibilites/{id}")
    public Compatibilite update(@PathVariable Long annonceId, @PathVariable Long id,
                                @Valid @RequestBody Compatibilite c) {
        return service.update(annonceId, id, c);
    }

    @DeleteMapping("/{annonceId}/compatibilites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long annonceId, @PathVariable Long id) {
        service.delete(annonceId, id);
    }

    // ---- Pieces compatibles avec un vehicule (F6) ----

    @GetMapping("/compatible")
    public Page<Annonce> compatible(@RequestParam String marque,
                                    @RequestParam String modele,
                                    @RequestParam int annee,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int size) {
        return service.findCompatibleAnnonces(marque, modele, annee, PageRequest.of(page, size));
    }
}
