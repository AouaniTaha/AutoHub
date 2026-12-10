package tn.esprit.autoloc.appointement.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.appointement.dto.MaintenanceRecordDto;
import tn.esprit.autoloc.appointement.dto.VehicleInfoDto;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Accès Vehicle protégé par circuit breaker.
 * forceDown=true (query Postman) ou propriété simulate-down simule une panne.
 */
@Service
@RequiredArgsConstructor
public class VehicleGateway {

    private final VehicleClient vehicleClient;

    @Value("${autohub.clients.vehicle.simulate-down:false}")
    private boolean simulateDownByConfig;

    @CircuitBreaker(name = "vehicle", fallbackMethod = "fallbackVehicle")
    public Optional<VehicleInfoDto> getVehicle(Long vehicleId, boolean forceDown) {
        ensureVehicleUp(forceDown);
        return Optional.ofNullable(vehicleClient.getVehicle(vehicleId));
    }

    @CircuitBreaker(name = "vehicle", fallbackMethod = "fallbackMaintenance")
    public List<MaintenanceRecordDto> getMaintenanceRecords(Long vehicleId, boolean forceDown) {
        ensureVehicleUp(forceDown);
        return vehicleClient.getMaintenanceRecords(vehicleId);
    }

    private void ensureVehicleUp(boolean forceDown) {
        if (simulateDownByConfig || forceDown) {
            throw new IllegalStateException("Microservice VEHICLE indisponible (simulation / panne).");
        }
    }

    @SuppressWarnings("unused")
    private Optional<VehicleInfoDto> fallbackVehicle(Long vehicleId, boolean forceDown, Throwable ex) {
        return Optional.empty();
    }

    @SuppressWarnings("unused")
    private List<MaintenanceRecordDto> fallbackMaintenance(Long vehicleId, boolean forceDown, Throwable ex) {
        return Collections.emptyList();
    }
}
