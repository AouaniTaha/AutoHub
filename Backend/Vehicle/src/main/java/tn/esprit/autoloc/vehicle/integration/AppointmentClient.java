package tn.esprit.autoloc.vehicle.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "appointment", contextId = "appointmentCreateClient")
public interface AppointmentClient {

    @PostMapping("/api/appointments")
    RemoteAppointmentDto createAppointment(@RequestBody AppointmentRequest request);
}
