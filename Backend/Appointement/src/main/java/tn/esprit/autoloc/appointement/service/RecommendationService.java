package tn.esprit.autoloc.appointement.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.autoloc.appointement.client.GarageClient;
import tn.esprit.autoloc.appointement.client.VehicleGateway;
import tn.esprit.autoloc.appointement.dto.*;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final int OIL_KM = 10_000;
    private static final int OIL_MONTHS = 12;
    private static final int BRAKES_KM = 30_000;
    private static final int TIRES_KM = 40_000;

    private final VehicleGateway vehicleGateway;
    private final GarageClient garageClient;

    public RecommendationsResponse recommend(Long vehicleId, boolean forceVehicleDown) {
        return recommend(vehicleId, 1L, forceVehicleDown);
    }

    public RecommendationsResponse recommend(Long vehicleId, Long garageId, boolean forceVehicleDown) {
        Optional<VehicleInfoDto> vehicleOpt = vehicleGateway.getVehicle(vehicleId, forceVehicleDown);

        if (vehicleOpt.isEmpty()) {
            return RecommendationsResponse.builder()
                    .vehicleId(vehicleId)
                    .vehicleVerified(false)
                    .message("véhicule non vérifié")
                    .recommendations(List.of())
                    .build();
        }

        VehicleInfoDto vehicle = vehicleOpt.get();
        List<MaintenanceRecordDto> records =
                vehicleGateway.getMaintenanceRecords(vehicleId, forceVehicleDown);
        Map<String, MaintenanceRecordDto> lastByType = records.stream()
                .filter(r -> r.getType() != null)
                .collect(Collectors.toMap(
                        MaintenanceRecordDto::getType,
                        Function.identity(),
                        (a, b) -> {
                            if (a.getDoneAt() == null) {
                                return b;
                            }
                            if (b.getDoneAt() == null) {
                                return a;
                            }
                            return a.getDoneAt().isAfter(b.getDoneAt()) ? a : b;
                        }));

        Long targetGarageId = garageId != null ? garageId : 1L;
        Map<String, GarageServiceDto> catalogByType = garageClient.getServiceCatalog(targetGarageId).stream()
                .filter(s -> s.getType() != null)
                .collect(Collectors.toMap(GarageServiceDto::getType, Function.identity(), (a, b) -> a));

        List<ServiceRecommendationDto> recommendations = new ArrayList<>();
        maybeAddOil(recommendations, vehicle, lastByType.get("OIL_CHANGE"), catalogByType.get("OIL_CHANGE"));
        maybeAddBrakes(recommendations, vehicle, lastByType.get("BRAKES"), catalogByType.get("BRAKES"));
        maybeAddTires(recommendations, vehicle, lastByType.get("TIRES"), catalogByType.get("TIRES"));

        return RecommendationsResponse.builder()
                .vehicleId(vehicleId)
                .vehicleVerified(true)
                .mileageKm(vehicle.getMileageKm())
                .message(recommendations.isEmpty()
                        ? "Aucun entretien à prévoir pour le moment"
                        : "Services à prévoir selon le kilométrage et l'historique")
                .recommendations(recommendations)
                .build();
    }

    private void maybeAddOil(List<ServiceRecommendationDto> out,
                             VehicleInfoDto vehicle,
                             MaintenanceRecordDto last,
                             GarageServiceDto service) {
        int kmSince = last == null ? vehicle.getMileageKm() : vehicle.getMileageKm() - last.getMileageKm();
        long monthsSince = last == null || last.getDoneAt() == null
                ? OIL_MONTHS + 1
                : ChronoUnit.MONTHS.between(last.getDoneAt(), LocalDate.now());

        boolean dueByKm = kmSince >= OIL_KM;
        boolean dueByTime = monthsSince >= OIL_MONTHS;
        if (!dueByKm && !dueByTime) {
            return;
        }

        String urgency = (kmSince >= OIL_KM + 2_000 || monthsSince >= OIL_MONTHS + 2) ? "HIGH" : "MEDIUM";
        String reason = dueByKm && dueByTime
                ? kmSince + " km et " + monthsSince + " mois depuis la dernière vidange"
                : dueByKm
                ? kmSince + " km depuis la dernière vidange (seuil " + OIL_KM + " km)"
                : monthsSince + " mois depuis la dernière vidange (seuil " + OIL_MONTHS + " mois)";

        out.add(buildRecommendation("OIL_CHANGE", "Vidange", urgency, reason, service));
    }

    private void maybeAddBrakes(List<ServiceRecommendationDto> out,
                                VehicleInfoDto vehicle,
                                MaintenanceRecordDto last,
                                GarageServiceDto service) {
        int kmSince = last == null ? vehicle.getMileageKm() : vehicle.getMileageKm() - last.getMileageKm();
        if (kmSince < BRAKES_KM) {
            return;
        }
        String urgency = kmSince >= BRAKES_KM + 5_000 ? "HIGH" : "MEDIUM";
        out.add(buildRecommendation("BRAKES", "Freins", urgency,
                kmSince + " km depuis le dernier contrôle freins (seuil " + BRAKES_KM + " km)", service));
    }

    private void maybeAddTires(List<ServiceRecommendationDto> out,
                               VehicleInfoDto vehicle,
                               MaintenanceRecordDto last,
                               GarageServiceDto service) {
        int kmSince = last == null ? vehicle.getMileageKm() : vehicle.getMileageKm() - last.getMileageKm();
        if (kmSince < TIRES_KM) {
            return;
        }
        String urgency = kmSince >= TIRES_KM + 5_000 ? "HIGH" : "MEDIUM";
        out.add(buildRecommendation("TIRES", "Pneus", urgency,
                kmSince + " km depuis le dernier changement de pneus (seuil " + TIRES_KM + " km)", service));
    }

    private ServiceRecommendationDto buildRecommendation(String type,
                                                         String defaultName,
                                                         String urgency,
                                                         String reason,
                                                         GarageServiceDto service) {
        return ServiceRecommendationDto.builder()
                .serviceType(type)
                .serviceName(service != null ? service.getName() : defaultName)
                .urgency(urgency)
                .reason(reason)
                .suggestedGarageId(service != null ? service.getGarageId() : 1L)
                .suggestedServiceId(service != null ? service.getServiceId() : null)
                .price(service != null ? service.getPrice() : null)
                .build();
    }
}
