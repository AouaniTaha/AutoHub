package tn.esprit.autoloc.vehicle.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.vehicle.dto.ModelDto;
import tn.esprit.autoloc.vehicle.service.ModelService;

import java.util.List;

@RestController
@RequestMapping("/api/models")
@RequiredArgsConstructor
public class ModelController {

    private final ModelService modelService;

    @PostMapping
    public ResponseEntity<ModelDto> create(@Valid @RequestBody ModelDto modelDto) {
        ModelDto created = modelService.create(modelDto);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ModelDto> update(@PathVariable Long id, @Valid @RequestBody ModelDto modelDto) {
        ModelDto updated = modelService.update(id, modelDto);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ModelDto> findById(@PathVariable Long id) {
        ModelDto model = modelService.findById(id);
        return ResponseEntity.ok(model);
    }

    @GetMapping
    public ResponseEntity<List<ModelDto>> findAll() {
        List<ModelDto> models = modelService.findAll();
        return ResponseEntity.ok(models);
    }

    @GetMapping("/brand/{brandId}")
    public ResponseEntity<List<ModelDto>> findByBrandId(@PathVariable Long brandId) {
        List<ModelDto> models = modelService.findByBrandId(brandId);
        return ResponseEntity.ok(models);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        modelService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
