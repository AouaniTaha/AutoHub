package tn.esprit.autoloc.appointement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.autoloc.appointement.dto.AppointmentRequest;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentStatus;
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
        assertThrows(IllegalArgumentException.class, () -> appointmentService.getById(created.getId()));
    }
}
