package tn.esprit.autoloc.appointement.client;

import tn.esprit.autoloc.appointement.dto.MaintenanceRecordDto;
import tn.esprit.autoloc.appointement.dto.VehicleInfoDto;

import java.util.List;

/**
 * Contrat d'appel synchrone vers le microservice VEHICLE.
 */
public interface VehicleClient {

    VehicleInfoDto getVehicle(Long vehicleId);

    List<MaintenanceRecordDto> getMaintenanceRecords(Long vehicleId);
}
