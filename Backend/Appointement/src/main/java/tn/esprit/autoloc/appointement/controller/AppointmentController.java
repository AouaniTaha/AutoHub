package tn.esprit.autoloc.appointement.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.dto.CancelRequest;
import tn.esprit.autoloc.appointement.dto.RecommendationsResponse;
import tn.esprit.autoloc.appointement.dto.RescheduleRequest;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;
import tn.esprit.autoloc.appointement.dto.VerifiedBookingRequest;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentHistory;
import tn.esprit.autoloc.appointement.model.OutboxEvent;
import tn.esprit.autoloc.appointement.model.ProcessedEvent;
import tn.esprit.autoloc.appointement.service.AppointmentService;
import tn.esprit.autoloc.appointement.service.RecommendationService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final RecommendationService recommendationService;

    @PostMapping
    public ResponseEntity<Appointment> create(@Valid @RequestBody AppointmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentService.book(request));
    }

    /**
     * S3 — réservation vérifiée et chiffrée côté serveur (appel sync VEHICLE + GARAGE).
     * forceVehicleDown=true simule une panne Vehicle → repli gracieux (vehicleVerified=false).
     */
    @PostMapping("/book-verified")
    public ResponseEntity<Appointment> bookVerified(
            @Valid @RequestBody VerifiedBookingRequest request,
            @RequestParam(defaultValue = "false") boolean forceVehicleDown) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(appointmentService.bookVerified(request, forceVehicleDown));
    }

    @GetMapping
    public ResponseEntity<List<Appointment>> getAll() {
        return ResponseEntity.ok(appointmentService.getAll());
    }

    /**
     * S2 — recommandations d'entretien (appel sync Vehicle + Garage).
     * forceVehicleDown=true simule une panne Vehicle → fallback circuit breaker.
     */
    @GetMapping("/outbox")
    public ResponseEntity<List<OutboxEvent>> outbox() {
        return ResponseEntity.ok(appointmentService.getOutbox());
    }

    @GetMapping("/processed-events")
    public ResponseEntity<List<ProcessedEvent>> processedEvents() {
        return ResponseEntity.ok(appointmentService.getProcessedEvents());
    }

    @PatchMapping("/{id}/link-order")
    public ResponseEntity<Appointment> linkOrder(@PathVariable UUID id,
                                                 @RequestParam Long orderId,
                                                 @RequestParam(required = false) UUID changedBy) {
        return ResponseEntity.ok(appointmentService.linkOrder(id, orderId, changedBy));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<RecommendationsResponse> recommendations(
            @RequestParam Long vehicleId,
            @RequestParam(defaultValue = "1") Long garageId,
            @RequestParam(defaultValue = "false") boolean forceVehicleDown) {
        return ResponseEntity.ok(recommendationService.recommend(vehicleId, garageId, forceVehicleDown));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Appointment> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(appointmentService.getById(id));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<AppointmentHistory>> getHistory(@PathVariable UUID id) {
        return ResponseEntity.ok(appointmentService.getHistory(id));
    }

    @GetMapping("/{id}/alternatives")
    public ResponseEntity<List<SlotAlternativeDto>> getAlternatives(@PathVariable UUID id) {
        return ResponseEntity.ok(appointmentService.getAlternatives(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Appointment> update(@PathVariable UUID id,
                                              @Valid @RequestBody AppointmentRequest request) {
        return ResponseEntity.ok(appointmentService.update(id, request));
    }

    @PatchMapping("/{id}/confirm")
    public ResponseEntity<Appointment> confirm(@PathVariable UUID id,
                                               @RequestParam(required = false) UUID changedBy) {
        return ResponseEntity.ok(appointmentService.confirm(id, changedBy));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Appointment> cancel(@PathVariable UUID id,
                                              @RequestBody(required = false) CancelRequest request) {
        String reason = request != null ? request.getReason() : null;
        UUID changedBy = request != null ? request.getChangedBy() : null;
        return ResponseEntity.ok(appointmentService.cancel(id, reason, changedBy));
    }

    @PatchMapping("/{id}/complete")
    public ResponseEntity<Appointment> complete(@PathVariable UUID id,
                                                @RequestParam(required = false) UUID changedBy) {
        return ResponseEntity.ok(appointmentService.complete(id, changedBy));
    }

    @PatchMapping("/{id}/reschedule")
    public ResponseEntity<Appointment> reschedule(@PathVariable UUID id,
                                                  @Valid @RequestBody RescheduleRequest request) {
        return ResponseEntity.ok(appointmentService.reschedule(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        appointmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
