package tn.esprit.autoloc.garage.service;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.Mechanic;
import tn.esprit.autoloc.garage.domain.ServiceOffer;
import tn.esprit.autoloc.garage.web.dto.EligibilityResponse;
import tn.esprit.autoloc.garage.web.dto.Recommendation;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Business logic that needs a vehicle: whether a garage is qualified for the
 * vehicle's brand, and which of the garage's services its mileage calls for.
 * Vehicle data is read live and never copied into Garage's database.
 */
@Service
@Transactional(readOnly = true)
public class VehicleService {

    private static final Logger log = LoggerFactory.getLogger(VehicleService.class);

    private static final int OIL_CHANGE_KM = 15_000;
    private static final int MAJOR_SERVICE_KM = 30_000;

    private final VehicleClient vehicleClient;

    public VehicleService(VehicleClient vehicleClient) {
        this.vehicleClient = vehicleClient;
    }

    public EligibilityResponse eligibility(Garage garage, long vehicleId) {
        VehicleDto vehicle;
        try {
            vehicle = vehicleClient.vehicle(vehicleId);
        } catch (FeignException.NotFound e) {
            throw new VehicleNotFoundException(vehicleId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES unavailable for vehicle {}: {}", vehicleId, e.toString());
            return degraded(garage, vehicleId);
        }

        if (vehicle == null || vehicle.modelId() == null) {
            return degraded(garage, vehicleId);
        }

        ModelDto model = safeModel(vehicle.modelId());
        if (model == null || model.brandId() == null) {
            return degraded(garage, vehicleId);
        }
        BrandDto brand = safeBrand(model.brandId());
        if (brand == null) {
            return degraded(garage, vehicleId);
        }

        Set<String> required = new LinkedHashSet<>();
        garage.getServices().stream()
                .filter(s -> Boolean.TRUE.equals(s.getActive()))
                .map(ServiceOffer::getServiceTypeCode)
                .forEach(required::add);

        Set<String> qualified = qualifiedServiceTypes(garage);
        List<String> missing = required.stream().filter(code -> !qualified.contains(code)).toList();

        return new EligibilityResponse(
                garage.getId().toString(),
                vehicleId,
                brand.name(),
                model.name(),
                isBrandServed(garage, brand.name()),
                List.copyOf(required),
                List.copyOf(qualified),
                missing,
                false);
    }

    public List<Recommendation> recommendations(Garage garage, long vehicleId, int limit) {
        VehicleDto vehicle;
        try {
            vehicle = vehicleClient.vehicle(vehicleId);
        } catch (FeignException.NotFound e) {
            throw new VehicleNotFoundException(vehicleId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES unavailable for vehicle {}: {}", vehicleId, e.toString());
            return List.of();
        }
        if (vehicle == null || vehicle.mileage() == null) {
            return List.of();
        }

        int mileage = vehicle.mileage();
        String reason = mileage <= OIL_CHANGE_KM
                ? "Entretien courant (<= " + OIL_CHANGE_KM + " km)"
                : mileage <= MAJOR_SERVICE_KM
                ? "Révision intermédiaire (<= " + MAJOR_SERVICE_KM + " km)"
                : "Entretien majeur (> " + MAJOR_SERVICE_KM + " km)";

        Set<String> due = new LinkedHashSet<>();
        due.add("VIDANGE");
        if (mileage > OIL_CHANGE_KM) {
            due.add("REVISION");
        }
        if (mileage > MAJOR_SERVICE_KM) {
            due.add("FREINAGE");
        }

        Set<String> qualified = qualifiedServiceTypes(garage);
        return garage.getServices().stream()
                .filter(s -> Boolean.TRUE.equals(s.getActive()))
                .filter(s -> due.contains(s.getServiceTypeCode()))
                .filter(s -> qualified.contains(s.getServiceTypeCode()))
                .limit(Math.max(1, limit))
                .map(s -> new Recommendation(s.getServiceTypeCode(), s.getNom(), s.getPrix(),
                        s.getDureeMin(), reason, false))
                .toList();
    }

    private ModelDto safeModel(long modelId) {
        try {
            return vehicleClient.model(modelId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES model {} unavailable: {}", modelId, e.toString());
            return null;
        }
    }

    private BrandDto safeBrand(long brandId) {
        try {
            return vehicleClient.brand(brandId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES brand {} unavailable: {}", brandId, e.toString());
            return null;
        }
    }

    private EligibilityResponse degraded(Garage garage, long vehicleId) {
        Set<String> required = new LinkedHashSet<>();
        garage.getServices().stream()
                .filter(s -> Boolean.TRUE.equals(s.getActive()))
                .map(ServiceOffer::getServiceTypeCode)
                .forEach(required::add);

        return new EligibilityResponse(
                garage.getId().toString(),
                vehicleId,
                null,
                null,
                false,
                List.copyOf(required),
                List.copyOf(qualifiedServiceTypes(garage)),
                List.of(),
                true);
    }

    private boolean isBrandServed(Garage garage, String brandName) {
        List<String> marques = garage.getMarques();
        if (marques == null || marques.isEmpty()) {
            return true;
        }
        if (brandName == null) {
            return false;
        }
        String wanted = brandName.trim().toLowerCase(Locale.ROOT);
        return marques.stream()
                .filter(m -> m != null)
                .map(m -> m.trim().toLowerCase(Locale.ROOT))
                .anyMatch(wanted::equals);
    }

    private Set<String> qualifiedServiceTypes(Garage garage) {
        Set<String> codes = new LinkedHashSet<>();
        if (garage.getMechanics() == null) {
            return codes;
        }
        for (Mechanic mechanic : garage.getMechanics()) {
            if (!Boolean.TRUE.equals(mechanic.getDisponible()) || mechanic.getQualifications() == null) {
                continue;
            }
            mechanic.getQualifications().forEach(q -> codes.add(q.getServiceTypeCode()));
        }
        return codes;
    }
}
