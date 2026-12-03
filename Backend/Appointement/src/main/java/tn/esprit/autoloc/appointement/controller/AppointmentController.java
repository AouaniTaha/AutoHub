package tn.esprit.autoloc.appointement.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.dto.CancelRequest;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentHistory;
import tn.esprit.autoloc.appointement.service.AppointmentService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    @PostMapping
    public ResponseEntity<Appointment> create(@Valid @RequestBody AppointmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentService.book(request));
    }

    @GetMapping
    public ResponseEntity<List<Appointment>> getAll() {
        return ResponseEntity.ok(appointmentService.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Appointment> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(appointmentService.getById(id));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<AppointmentHistory>> getHistory(@PathVariable UUID id) {
        return ResponseEntity.ok(appointmentService.getHistory(id));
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

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        appointmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
