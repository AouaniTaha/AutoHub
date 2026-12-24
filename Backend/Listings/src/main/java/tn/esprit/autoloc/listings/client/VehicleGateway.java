package tn.esprit.autoloc.listings.client;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.listings.client.dto.VehicleBrandDto;
import tn.esprit.autoloc.listings.client.dto.VehicleDto;
import tn.esprit.autoloc.listings.client.dto.VehicleModelDto;
import tn.esprit.autoloc.listings.exception.ServiceUnavailableException;

import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class VehicleGateway {

    private final VehicleClient client;

    public Optional<VehicleDto> find(String vehicleId) {
        try {
            VehicleDto v = client.getById(vehicleId);
            if (v == null) {
                return Optional.empty();
            }
            if ((v.marque() == null || v.modele() == null || v.annee() == null) && v.modelId() != null) {
                v = enrichFromModel(v);
            }
            return Optional.of(v);
        } catch (FeignException.NotFound e) {
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("Appel Vehicle en echec ({}) : {}", vehicleId, e.toString());
            throw new ServiceUnavailableException("VEHICLE_SERVICE_UNAVAILABLE",
                    "Le service vehicule est indisponible, reessayez plus tard");
        }
    }

    private VehicleDto enrichFromModel(VehicleDto v) {
        VehicleModelDto model = fetchModel(v.modelId());
        if (model == null) {
            return v;
        }
        String modele = v.modele() != null ? v.modele() : model.name();
        Integer annee = v.annee() != null ? v.annee() : parseYear(model.year());
        String marque = v.marque() != null ? v.marque() : model.brandName();
        if (marque == null && model.brandId() != null) {
            VehicleBrandDto brand = fetchBrand(model.brandId());
            if (brand != null) {
                marque = brand.name();
            }
        }
        return new VehicleDto(v.id(), marque, modele, annee, v.ownerId(), v.modelId());
    }

    private VehicleModelDto fetchModel(Long modelId) {
        try {
            return client.getModelById(modelId);
        } catch (FeignException.NotFound e) {
            return null;
        }
    }

    private VehicleBrandDto fetchBrand(Long brandId) {
        try {
            return client.getBrandById(brandId);
        } catch (FeignException.NotFound e) {
            return null;
        }
    }

    private Integer parseYear(String year) {
        if (year == null || year.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(year.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
