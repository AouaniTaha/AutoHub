package tn.esprit.autoloc.appointement.client;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.appointement.client.feign.VehicleFeignClient;
import tn.esprit.autoloc.appointement.dto.MaintenanceRecordDto;
import tn.esprit.autoloc.appointement.dto.VehicleInfoDto;

import java.util.Collections;
import java.util.List;

/**
 * Adaptateur réel vers VEHICLE via OpenFeign / Eureka.
 * Activé avec autohub.clients.mode=eureka (ou CLIENTS_MODE=eureka).
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "autohub.clients.mode", havingValue = "eureka")
public class FeignVehicleClientAdapter implements VehicleClient {

    private final VehicleFeignClient vehicleFeignClient;

    @Override
    public VehicleInfoDto getVehicle(Long vehicleId) {
        return vehicleFeignClient.getVehicle(vehicleId);
    }

    @Override
    public List<MaintenanceRecordDto> getMaintenanceRecords(Long vehicleId) {
        List<MaintenanceRecordDto> records = vehicleFeignClient.getMaintenanceRecords(vehicleId);
        return records != null ? records : Collections.emptyList();
    }
}
