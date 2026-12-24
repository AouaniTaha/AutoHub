package tn.esprit.autoloc.appointement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.messaging.GarageCatalogEventService;
import tn.esprit.autoloc.appointement.messaging.OrderEventService;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.PartsStatus;
import tn.esprit.autoloc.appointement.service.AppointmentService;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AsyncEventsTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private GarageCatalogEventService garageCatalogEventService;

    @Autowired
    private OrderEventService orderEventService;

    @Test
    void garageServiceUpdatedAdjustsPendingOnlyAndIsIdempotent() {
        UUID customerId = UUID.randomUUID();
        OffsetDateTime start = OffsetDateTime.now().plusDays(20).withHour(9).withMinute(0).withSecond(0).withNano(0);

        Appointment pending = appointmentService.book(buildRequest(customerId, 77L, 501L, "Vidange Async", 77L, start, new BigDecimal("80.00")));
        Appointment confirmed = appointmentService.book(buildRequest(customerId, 77L, 501L, "Vidange Async", 78L, start, new BigDecimal("80.00")));
        appointmentService.confirm(confirmed.getId(), customerId);

        UUID eventId = UUID.randomUUID();
        String envelopeJson = """
                {
                  "eventId": "%s",
                  "type": "GARAGE_SERVICE_UPDATED",
                  "version": 1,
                  "payload": {
                    "garageId": "77",
                    "serviceId": "501",
                    "nom": "Vidange Async",
                    "oldPrice": 80.00,
                    "newPrice": 99.50,
                    "oldDurationMin": 60,
                    "newDurationMin": 90
                  }
                }
                """.formatted(eventId);

        int firstRun = garageCatalogEventService.handleServiceUpdated(envelopeJson);
        assertEquals(1, firstRun);

        Appointment pendingAfter = appointmentService.getById(pending.getId());
        assertEquals(0, new BigDecimal("99.50").compareTo(pendingAfter.getPrice()));
        assertEquals(start.plusMinutes(90), pendingAfter.getEndAt());
        assertNotNull(pendingAfter.getNotice());

        // CONFIRMED appointment keeps locked price and duration
        Appointment confirmedAfter = appointmentService.getById(confirmed.getId());
        assertEquals(0, new BigDecimal("80.00").compareTo(confirmedAfter.getPrice()));
        assertEquals(start.plusHours(1), confirmedAfter.getEndAt());

        // Duplicate eventId is ignored
        assertEquals(0, garageCatalogEventService.handleServiceUpdated(envelopeJson));
        assertTrue(appointmentService.getProcessedEvents().stream().anyMatch(e -> eventId.equals(e.getEventId())));
    }

    @Test
    void garageServiceUpdatedDetectsDurationConflict() {
        UUID customerId = UUID.randomUUID();
        OffsetDateTime start = OffsetDateTime.now().plusDays(25).withHour(10).withMinute(0).withSecond(0).withNano(0);

        Appointment first = appointmentService.book(buildRequest(customerId, 88L, 601L, "Freins Async", 91L, start, new BigDecimal("200.00")));
        // Next appointment right after first (11:00 - 12:00)
        appointmentService.book(buildRequest(customerId, 88L, 602L, "Pneus Async", 91L, start.plusHours(1), new BigDecimal("100.00")));

        UUID eventId = UUID.randomUUID();
        String json = """
                {
                  "eventId": "%s",
                  "garageId": "88",
                  "serviceId": "601",
                  "nom": "Freins Async",
                  "newDurationMin": 120
                }
                """.formatted(eventId);

        assertEquals(1, garageCatalogEventService.handleServiceUpdated(json));

        Appointment updated = appointmentService.getById(first.getId());
        // endAt stays at 11:00 to avoid overlap, and conflict notice is recorded
        assertEquals(start.plusHours(1), updated.getEndAt());
        assertTrue(updated.getNotice().contains("Conflit"));
        assertTrue(appointmentService.getOutbox().stream()
                .anyMatch(e -> first.getId().equals(e.getAggregateId()) && "APPOINTMENT_DURATION_CONFLICT".equals(e.getType())));
    }

    @Test
    void orderPaidAndCancelledUpdatePartsStatusIdempotently() {
        UUID customerId = UUID.randomUUID();
        OffsetDateTime start = OffsetDateTime.now().plusDays(30).withHour(14).withMinute(0).withSecond(0).withNano(0);

        Appointment appt = appointmentService.book(buildRequest(customerId, 99L, 701L, "Embrayage", null, start, new BigDecimal("450.00")));
        appointmentService.linkOrder(appt.getId(), 1234L, customerId);
        assertEquals(PartsStatus.WAITING_PARTS, appointmentService.getById(appt.getId()).getPartsStatus());

        String paidEventId = UUID.randomUUID().toString();
        String paidJson = """
                {
                  "orderId": 1234,
                  "buyerId": "%s",
                  "totalAmount": 250.00,
                  "paymentMethod": "CARD",
                  "itemCount": 2
                }
                """.formatted(customerId);

        assertEquals(1, orderEventService.handleOrderPaid(paidJson, paidEventId));
        assertEquals(PartsStatus.READY, appointmentService.getById(appt.getId()).getPartsStatus());
        assertEquals(0, orderEventService.handleOrderPaid(paidJson, paidEventId));

        String cancelEventId = UUID.randomUUID().toString();
        String cancelJson = """
                {
                  "orderId": 1234,
                  "buyerId": "%s",
                  "reason": "Rupture de stock",
                  "refundRequested": true
                }
                """.formatted(customerId);

        assertEquals(1, orderEventService.handleOrderCancelled(cancelJson, cancelEventId));
        Appointment afterCancel = appointmentService.getById(appt.getId());
        assertEquals(PartsStatus.ORDER_CANCELLED, afterCancel.getPartsStatus());
        assertTrue(afterCancel.getNotice().contains("Rupture de stock"));
        assertTrue(appointmentService.getOutbox().stream()
                .anyMatch(e -> appt.getId().equals(e.getAggregateId()) && "APPOINTMENT_PARTS_READY".equals(e.getType())));
        assertTrue(appointmentService.getOutbox().stream()
                .anyMatch(e -> appt.getId().equals(e.getAggregateId()) && "APPOINTMENT_PARTS_CANCELLED".equals(e.getType())));
    }

    private AppointmentRequest buildRequest(UUID customerId,
                                            Long garageId,
                                            Long serviceId,
                                            String serviceName,
                                            Long mechanicId,
                                            OffsetDateTime startAt,
                                            BigDecimal price) {
        AppointmentRequest request = new AppointmentRequest();
        request.setCustomerId(customerId);
        request.setVehicleId(42L);
        request.setGarageId(garageId);
        request.setServiceId(serviceId);
        request.setServiceName(serviceName);
        request.setMechanicId(mechanicId);
        request.setPrice(price);
        request.setStartAt(startAt);
        request.setEndAt(startAt.plusHours(1));
        return request;
    }
}
