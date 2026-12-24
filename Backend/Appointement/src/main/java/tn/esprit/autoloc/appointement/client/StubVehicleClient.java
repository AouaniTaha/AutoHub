package tn.esprit.autoloc.appointement.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.appointement.dto.MaintenanceRecordDto;
import tn.esprit.autoloc.appointement.dto.VehicleInfoDto;

import java.time.LocalDate;
import java.util.List;

/**
 * Stub Vehicle : données fictives pour démo S2.
 * Remplacer plus tard par un client Eureka (lb://VEHICLE).
 */
@Component
@ConditionalOnProperty(name = "autohub.clients.mode", havingValue = "stub", matchIfMissing = true)
public class StubVehicleClient implements VehicleClient {

    @Override
    public VehicleInfoDto getVehicle(Long vehicleId) {
        return VehicleInfoDto.builder()
                .id(vehicleId)
                .mileageKm(45_200)
                .brand("Peugeot")
                .model("208")
                .year(2019)
                .build();
    }

    @Override
    public List<MaintenanceRecordDto> getMaintenanceRecords(Long vehicleId) {
        // Dernière vidange il y a > 10 000 km et > 12 mois → HIGH
        // Freins il y a ~25 000 km → bientôt / HIGH selon règle 30 000
        // Pneus récemment → pas recommandé
        return List.of(
                MaintenanceRecordDto.builder()
                        .type("OIL_CHANGE")
                        .doneAt(LocalDate.now().minusMonths(14))
                        .mileageKm(32_000)
                        .build(),
                MaintenanceRecordDto.builder()
                        .type("BRAKES")
                        .doneAt(LocalDate.now().minusMonths(20))
                        .mileageKm(15_000)
                        .build(),
                MaintenanceRecordDto.builder()
                        .type("TIRES")
                        .doneAt(LocalDate.now().minusMonths(6))
                        .mileageKm(40_000)
                        .build()
        );
    }
}
