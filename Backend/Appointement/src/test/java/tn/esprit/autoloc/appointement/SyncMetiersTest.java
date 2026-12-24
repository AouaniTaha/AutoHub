package tn.esprit.autoloc.appointement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.autoloc.appointement.dto.RecommendationsResponse;
import tn.esprit.autoloc.appointement.dto.RescheduleRequest;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;
import tn.esprit.autoloc.appointement.dto.VerifiedBookingRequest;
import tn.esprit.autoloc.appointement.exception.BusinessException;
import tn.esprit.autoloc.appointement.exception.ResourceNotFoundException;
import tn.esprit.autoloc.appointement.exception.SlotTakenException;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentStatus;
import tn.esprit.autoloc.appointement.model.PartsStatus;
import tn.esprit.autoloc.appointement.service.AppointmentService;
import tn.esprit.autoloc.appointement.service.RecommendationService;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SyncMetiersTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private RecommendationService recommendationService;

    @Test
    void bookVerifiedComputesServerPriceDurationAndVehicleSnapshot() {
        UUID customerId = UUID.randomUUID();
        OffsetDateTime start = OffsetDateTime.now().plusDays(15).withHour(10).withMinute(0).withSecond(0).withNano(0);

        VerifiedBookingRequest request = new VerifiedBookingRequest();
        request.setCustomerId(customerId);
        request.setVehicleId(1L);
        request.setGarageId(1L);
        request.setServiceId(8L); // Freins -> 220.00, 90 min
        request.setMechanicId(11L);
        request.setStartAt(start);
        request.setOrderId(555L);

        Appointment booked = appointmentService.bookVerified(request, false);

        assertEquals(AppointmentStatus.PENDING, booked.getStatus());
        assertEquals("Freins", booked.getServiceName());
        assertEquals(0, new BigDecimal("220.00").compareTo(booked.getPrice()));
        assertEquals(start.plusMinutes(90), booked.getEndAt());
        assertTrue(booked.isVehicleVerified());
        assertNotNull(booked.getVehicleSnapshot());
        assertEquals("Peugeot", booked.getVehicleSnapshot().getBrand());
        assertEquals(555L, booked.getOrderId());
        assertEquals(PartsStatus.WAITING_PARTS, booked.getPartsStatus());
        assertTrue(appointmentService.getOutbox().stream()
                .anyMatch(e -> booked.getId().equals(e.getAggregateId()) && "APPOINTMENT_BOOKED".equals(e.getType())));
    }

    @Test
    void bookVerifiedGracefullyDegradesWhenVehicleIsDown() {
        VerifiedBookingRequest request = new VerifiedBookingRequest();
        request.setCustomerId(UUID.randomUUID());
        request.setVehicleId(1L);
        request.setGarageId(1L);
        request.setServiceId(9L); // Pneus -> 350.00, 45 min
        request.setMechanicId(12L);
        request.setStartAt(OffsetDateTime.now().plusDays(16).withHour(11).withMinute(0).withSecond(0).withNano(0));

        Appointment booked = appointmentService.bookVerified(request, true);

        assertFalse(booked.isVehicleVerified());
        assertNull(booked.getVehicleSnapshot());
        assertEquals(0, new BigDecimal("350.00").compareTo(booked.getPrice()));
        assertEquals(request.getStartAt().plusMinutes(45), booked.getEndAt());
        assertNotNull(booked.getNotice());
        assertTrue(booked.getNotice().contains("non vérifié"));
    }

    @Test
    void bookVerifiedRejectsUnknownServiceAndOverlappingSlot() {
        OffsetDateTime start = OffsetDateTime.now().plusDays(18).withHour(9).withMinute(0).withSecond(0).withNano(0);

        VerifiedBookingRequest unknown = new VerifiedBookingRequest();
        unknown.setCustomerId(UUID.randomUUID());
        unknown.setVehicleId(1L);
        unknown.setGarageId(1L);
        unknown.setServiceId(999L);
        unknown.setStartAt(start);
        assertThrows(ResourceNotFoundException.class, () -> appointmentService.bookVerified(unknown, false));

        VerifiedBookingRequest first = new VerifiedBookingRequest();
        first.setCustomerId(UUID.randomUUID());
        first.setVehicleId(1L);
        first.setGarageId(1L);
        first.setServiceId(7L); // Vidange -> 60 min
        first.setMechanicId(21L);
        first.setStartAt(start);
        appointmentService.bookVerified(first, false);

        VerifiedBookingRequest overlap = new VerifiedBookingRequest();
        overlap.setCustomerId(UUID.randomUUID());
        overlap.setVehicleId(2L);
        overlap.setGarageId(1L);
        overlap.setServiceId(7L);
        overlap.setMechanicId(21L);
        overlap.setStartAt(start.plusMinutes(30));

        SlotTakenException ex = assertThrows(SlotTakenException.class,
                () -> appointmentService.bookVerified(overlap, false));
        assertFalse(ex.getAlternatives().isEmpty());
    }

    @Test
    void rescheduleEnforcesRulesAndReturnsAlternatives() {
        UUID customerId = UUID.randomUUID();
        OffsetDateTime startA = OffsetDateTime.now().plusDays(40).withHour(10).withMinute(0).withSecond(0).withNano(0);

        VerifiedBookingRequest reqA = new VerifiedBookingRequest();
        reqA.setCustomerId(customerId);
        reqA.setVehicleId(1L);
        reqA.setGarageId(1L);
        reqA.setServiceId(7L);
        reqA.setMechanicId(31L);
        reqA.setStartAt(startA);
        Appointment apptA = appointmentService.bookVerified(reqA, false);
        appointmentService.confirm(apptA.getId(), customerId);

        // Reschedule #1 -> free slot, resets status to PENDING
        RescheduleRequest move1 = new RescheduleRequest();
        move1.setStartAt(startA.plusDays(1));
        move1.setEndAt(startA.plusDays(1).plusHours(1));
        move1.setMechanicId(31L);
        move1.setChangedBy(customerId);
        Appointment moved1 = appointmentService.reschedule(apptA.getId(), move1);
        assertEquals(AppointmentStatus.PENDING, moved1.getStatus());
        assertEquals(1, moved1.getRescheduleCount());

        // Block slot with apptB and trigger 409 SLOT_TAKEN + alternatives
        OffsetDateTime takenStart = startA.plusDays(3);
        VerifiedBookingRequest reqB = new VerifiedBookingRequest();
        reqB.setCustomerId(UUID.randomUUID());
        reqB.setVehicleId(2L);
        reqB.setGarageId(1L);
        reqB.setServiceId(7L);
        reqB.setMechanicId(31L);
        reqB.setStartAt(takenStart);
        appointmentService.bookVerified(reqB, false);

        RescheduleRequest clash = new RescheduleRequest();
        clash.setStartAt(takenStart);
        clash.setMechanicId(31L);
        SlotTakenException slotEx = assertThrows(SlotTakenException.class,
                () -> appointmentService.reschedule(apptA.getId(), clash));
        assertFalse(slotEx.getAlternatives().isEmpty());

        List<SlotAlternativeDto> alts = appointmentService.getAlternatives(apptA.getId());
        assertFalse(alts.isEmpty());

        // Reschedule #2 using first alternative
        RescheduleRequest move2 = new RescheduleRequest();
        move2.setStartAt(alts.get(0).getStartAt());
        move2.setEndAt(alts.get(0).getEndAt());
        move2.setMechanicId(alts.get(0).getMechanicId());
        Appointment moved2 = appointmentService.reschedule(apptA.getId(), move2);
        assertEquals(2, moved2.getRescheduleCount());

        // Reschedule #3 rejected (limit of 2)
        RescheduleRequest move3 = new RescheduleRequest();
        move3.setStartAt(startA.plusDays(8));
        BusinessException limitEx = assertThrows(BusinessException.class,
                () -> appointmentService.reschedule(apptA.getId(), move3));
        assertEquals("RESCHEDULE_LIMIT", limitEx.getCode());

        // Too late (< 24h) rejected
        VerifiedBookingRequest soonReq = new VerifiedBookingRequest();
        soonReq.setCustomerId(customerId);
        soonReq.setVehicleId(1L);
        soonReq.setGarageId(1L);
        soonReq.setServiceId(7L);
        soonReq.setMechanicId(35L);
        soonReq.setStartAt(OffsetDateTime.now().plusHours(4));
        Appointment soonAppt = appointmentService.bookVerified(soonReq, false);

        RescheduleRequest tooLate = new RescheduleRequest();
        tooLate.setStartAt(OffsetDateTime.now().plusDays(2));
        BusinessException tooLateEx = assertThrows(BusinessException.class,
                () -> appointmentService.reschedule(soonAppt.getId(), tooLate));
        assertEquals("TOO_LATE", tooLateEx.getCode());
    }

    @Test
    void recommendationsSupportGarageIdAndVehicleFallback() {
        RecommendationsResponse normal = recommendationService.recommend(1L, 3L, false);
        assertTrue(normal.isVehicleVerified());
        assertEquals(45_200, normal.getMileageKm());
        assertFalse(normal.getRecommendations().isEmpty());
        assertTrue(normal.getRecommendations().stream().allMatch(r -> Long.valueOf(3L).equals(r.getSuggestedGarageId())));

        RecommendationsResponse down = recommendationService.recommend(1L, 3L, true);
        assertFalse(down.isVehicleVerified());
        assertTrue(down.getRecommendations().isEmpty());
    }
}
