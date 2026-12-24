package tn.esprit.autoloc.appointement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.exception.BusinessException;
import tn.esprit.autoloc.appointement.exception.ResourceNotFoundException;
import tn.esprit.autoloc.appointement.exception.SlotTakenException;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentStatus;
import tn.esprit.autoloc.appointement.model.OutboxEvent;
import tn.esprit.autoloc.appointement.model.VehicleSnapshot;
import tn.esprit.autoloc.appointement.service.AppointmentService;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AppointementApplicationTests {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void crudAppointmentWorks() {
        UUID customerId = UUID.randomUUID();
        AppointmentRequest request = new AppointmentRequest();
        request.setCustomerId(customerId);
        request.setVehicleId(10L);
        request.setGarageId(5L);
        request.setServiceName("Vidange complète");
        request.setPrice(new BigDecimal("120.00"));
        request.setStartAt(OffsetDateTime.now().plusDays(1));
        request.setEndAt(OffsetDateTime.now().plusDays(1).plusHours(1));
        request.setVehicleSnapshot(VehicleSnapshot.builder()
                .brand("Peugeot")
                .model("208")
                .vehicleYear(2022)
                .build());

        // Create
        Appointment created = appointmentService.book(request);
        assertNotNull(created.getId());
        assertEquals(AppointmentStatus.PENDING, created.getStatus());

        // Read
        Appointment fetched = appointmentService.getById(created.getId());
        assertEquals("Vidange complète", fetched.getServiceName());
        assertEquals(1, appointmentService.getHistory(created.getId()).size());

        // Update / Confirm
        Appointment confirmed = appointmentService.confirm(created.getId(), customerId);
        assertEquals(AppointmentStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(2, appointmentService.getHistory(created.getId()).size());

        // Delete
        appointmentService.delete(created.getId());
        assertThrows(ResourceNotFoundException.class, () -> appointmentService.getById(created.getId()));
    }

    @Test
    void bookOverlapThrowsSlotTakenWithAlternativesAndEnrichedOutbox() throws Exception {
        UUID customerId = UUID.randomUUID();
        OffsetDateTime start = OffsetDateTime.now().plusDays(10).withHour(10).withMinute(0).withSecond(0).withNano(0);

        AppointmentRequest first = new AppointmentRequest();
        first.setCustomerId(customerId);
        first.setVehicleId(1L);
        first.setGarageId(2L);
        first.setServiceId(7L);
        first.setServiceName("Vidange \"express\"");
        first.setMechanicId(3L);
        first.setPrice(new BigDecimal("80.00"));
        first.setStartAt(start);
        first.setEndAt(start.plusHours(1));

        Appointment created = appointmentService.book(first);

        // Overlapping book throws 409 SlotTakenException with alternatives
        AppointmentRequest overlap = new AppointmentRequest();
        overlap.setCustomerId(UUID.randomUUID());
        overlap.setVehicleId(2L);
        overlap.setGarageId(2L);
        overlap.setServiceId(7L);
        overlap.setServiceName("Freins");
        overlap.setMechanicId(3L);
        overlap.setStartAt(start);
        overlap.setEndAt(start.plusHours(1));

        SlotTakenException ex = assertThrows(SlotTakenException.class, () -> appointmentService.book(overlap));
        assertNull(ex.getAppointmentId());
        assertFalse(ex.getAlternatives().isEmpty());

        // Enriched JSON outbox contains matching eventId and service metadata
        OutboxEvent event = appointmentService.getOutbox().stream()
                .filter(e -> created.getId().equals(e.getAggregateId()) && "APPOINTMENT_BOOKED".equals(e.getType()))
                .findFirst()
                .orElseThrow();
        JsonNode json = objectMapper.readTree(event.getPayload());
        assertEquals(event.getEventId().toString(), json.get("eventId").asText());
        assertEquals(2L, json.get("garageId").asLong());
        assertEquals(1L, json.get("vehicleId").asLong());
        assertEquals("Vidange \"express\"", json.get("serviceName").asText());
        assertEquals("PENDING", json.get("status").asText());

        // Update defaults endAt and records history
        AppointmentRequest updateReq = new AppointmentRequest();
        updateReq.setCustomerId(customerId);
        updateReq.setVehicleId(1L);
        updateReq.setGarageId(2L);
        updateReq.setServiceId(7L);
        updateReq.setServiceName("Vidange mise à jour");
        updateReq.setMechanicId(3L);
        updateReq.setStartAt(start.plusDays(3));
        updateReq.setEndAt(null);

        Appointment updated = appointmentService.update(created.getId(), updateReq);
        assertEquals(start.plusDays(3).plusHours(1), updated.getEndAt());
        assertEquals(2, appointmentService.getHistory(created.getId()).size());

        // Invalid date range rejected
        AppointmentRequest invalidDate = new AppointmentRequest();
        invalidDate.setCustomerId(customerId);
        invalidDate.setVehicleId(1L);
        invalidDate.setGarageId(2L);
        invalidDate.setStartAt(start.plusDays(5));
        invalidDate.setEndAt(start.plusDays(4));
        assertThrows(BusinessException.class, () -> appointmentService.update(created.getId(), invalidDate));

        // Update rejected once CANCELLED
        appointmentService.cancel(created.getId(), "Client indisponible", customerId);
        assertThrows(BusinessException.class, () -> appointmentService.update(created.getId(), updateReq));
    }
}
