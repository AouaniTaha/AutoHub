package tn.esprit.autoloc.vehicle.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.vehicle.dto.BrandDto;
import tn.esprit.autoloc.vehicle.service.BrandService;

import java.util.List;

@RestController
@RequestMapping("/api/brands")
@RequiredArgsConstructor
public class BrandController {

    private final BrandService brandService;

    @PostMapping
    public ResponseEntity<BrandDto> create(@Valid @RequestBody BrandDto brandDto) {
        BrandDto created = brandService.create(brandDto);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<BrandDto> update(@PathVariable Long id, @Valid @RequestBody BrandDto brandDto) {
        BrandDto updated = brandService.update(id, brandDto);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/{id}")
    public ResponseEntity<BrandDto> findById(@PathVariable Long id) {
        BrandDto brand = brandService.findById(id);
        return ResponseEntity.ok(brand);
    }

    @GetMapping
    public ResponseEntity<List<BrandDto>> findAll() {
        List<BrandDto> brands = brandService.findAll();
        return ResponseEntity.ok(brands);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        brandService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
