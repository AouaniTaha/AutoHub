package tn.esprit.autoloc.garage.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.autoloc.garage.service.BookingService;
import tn.esprit.autoloc.garage.web.dto.BookingResult;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Two-service synchronous endpoint: Vehicle (brand check) then Appointment (reservation). */
@RestController
@RequestMapping("/api")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    public record BookRequest(UUID customerId, UUID mechanicId, String startAt) {
    }

    @PostMapping("/garages/{garageId}/services/{serviceId}/bookings")
    public ResponseEntity<BookingResult> book(@PathVariable UUID garageId,
                                              @PathVariable UUID serviceId,
                                              @RequestParam long vehicleId,
                                              @RequestBody BookRequest request) {
        OffsetDateTime startAt;
        try {
            startAt = OffsetDateTime.parse(request.startAt());
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(bookingService.book(garageId, serviceId, vehicleId,
                request.customerId(), request.mechanicId(), startAt));
    }
}
