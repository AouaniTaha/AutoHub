package tn.esprit.autoloc.garage.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.autoloc.garage.client.dto.AppointmentDto;
import tn.esprit.autoloc.garage.client.dto.CreateAppointmentDto;

import java.util.List;
import java.util.UUID;

/** APPOINTMENT microservice, resolved through Eureka unless {@code garage.appointment.url} is set. */
@FeignClient(name = "APPOINTMENT", path = "/api", url = "${garage.appointment.url:}")
public interface AppointmentClient {

    @PostMapping("/appointments")
    AppointmentDto create(@RequestBody CreateAppointmentDto request);

    @GetMapping("/appointments/{id}")
    AppointmentDto byId(@PathVariable("id") UUID id);

    @GetMapping("/appointments")
    List<AppointmentDto> all();
}
