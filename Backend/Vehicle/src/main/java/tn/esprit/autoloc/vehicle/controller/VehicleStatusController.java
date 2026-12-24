package tn.esprit.autoloc.vehicle.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class VehicleStatusController {
    @Value("${server.port}")
    private int port;
    @Value("${HOSTNAME:localhost}")
    private String instance;

    @GetMapping("/api/vehicles/status")
    public Map<String, String> status() {
        return Map.of("service", "vehicles", "status", "UP", "port", String.valueOf(port), "instance", instance);
    }
}
