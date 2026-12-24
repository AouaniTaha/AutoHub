package tn.esprit.autoloc.vehicle.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.vehicle.dto.VehicleDto;
import tn.esprit.autoloc.vehicle.dto.InspectionBookingDto;
import tn.esprit.autoloc.vehicle.dto.ReservationSummaryDto;
import tn.esprit.autoloc.vehicle.dto.ReserveVehicleRequest;
import tn.esprit.autoloc.vehicle.integration.CompatiblePartDto;
import tn.esprit.autoloc.vehicle.service.VehicleService;
import tn.esprit.autoloc.vehicle.service.impl.VehicleWorkflowService;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;
    private final VehicleWorkflowService vehicleWorkflowService;

    @PostMapping("/{id}/publish")
    public ResponseEntity<VehicleDto> publish(@PathVariable Long id) {
        return ResponseEntity.ok(vehicleWorkflowService.publish(id));
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<VehicleDto> withdraw(@PathVariable Long id) {
        return ResponseEntity.ok(vehicleWorkflowService.withdraw(id));
    }

    @GetMapping("/{id}/compatible-parts")
    public ResponseEntity<List<CompatiblePartDto>> compatibleParts(
            @PathVariable Long id,
            @RequestParam(required = false) String etat,
            @RequestParam(required = false) BigDecimal prixMax) {
        return ResponseEntity.ok(vehicleWorkflowService.compatibleParts(id, etat, prixMax));
    }

    @PostMapping("/{id}/reserve")
    public ResponseEntity<ReservationSummaryDto> reserve(
            @PathVariable Long id, @Valid @RequestBody ReserveVehicleRequest request) {
        return ResponseEntity.ok(vehicleWorkflowService.reserve(id, request));
    }

    @PostMapping("/{id}/inspection")
    public ResponseEntity<InspectionBookingDto> bookInspection(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicleWorkflowService.bookInspection(id));
    }

    @PostMapping
    public ResponseEntity<VehicleDto> create(@Valid @RequestBody VehicleDto vehicleDto) {
        VehicleDto created = vehicleService.create(vehicleDto);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<VehicleDto> update(@PathVariable Long id, @Valid @RequestBody VehicleDto vehicleDto) {
        VehicleDto updated = vehicleService.update(id, vehicleDto);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleDto> findById(@PathVariable Long id) {
        VehicleDto vehicle = vehicleService.findById(id);
        return ResponseEntity.ok(vehicle);
    }

    @GetMapping
    public ResponseEntity<List<VehicleDto>> findAll() {
        List<VehicleDto> vehicles = vehicleService.findAll();
        return ResponseEntity.ok(vehicles);
    }

    @GetMapping("/model/{modelId}")
    public ResponseEntity<List<VehicleDto>> findByModelId(@PathVariable Long modelId) {
        List<VehicleDto> vehicles = vehicleService.findByModelId(modelId);
        return ResponseEntity.ok(vehicles);
    }

    @GetMapping("/available")
    public ResponseEntity<List<VehicleDto>> findAvailable() {
        List<VehicleDto> vehicles = vehicleService.findAvailable();
        return ResponseEntity.ok(vehicles);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<VehicleDto>> findByStatus(@PathVariable String status) {
        List<VehicleDto> vehicles = vehicleService.findByStatus(status);
        return ResponseEntity.ok(vehicles);
    }

    @GetMapping("/owner/{ownerId}")
    public ResponseEntity<List<VehicleDto>> findByOwnerId(@PathVariable Long ownerId) {
        List<VehicleDto> vehicles = vehicleService.findByOwnerId(ownerId);
        return ResponseEntity.ok(vehicles);
    }

    @PatchMapping("/{id}/availability")
    public ResponseEntity<Void> updateAvailability(@PathVariable Long id, @RequestParam Boolean available) {
        vehicleService.updateAvailability(id, available);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        vehicleService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
