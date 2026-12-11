package tn.esprit.autoloc.garage.service;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.AppointmentClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.AppointmentDto;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.CreateAppointmentDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.ExternalRef;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.Mechanic;
import tn.esprit.autoloc.garage.domain.ServiceOffer;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.ServiceOfferRepository;
import tn.esprit.autoloc.garage.web.dto.BookingResult;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Third two-service synchronous feature: book a garage service for a vehicle.
 *
 * <p>Garage makes the decisions only it can make — the service belongs to the
 * garage, is active, a qualified mechanic exists, and the garage serves the
 * vehicle's brand — then hands the reservation to APPOINTMENT with a
 * {@link CreateAppointmentDto.VehicleSnapshotDto} so the appointment carries the
 * vehicle identity even if VEHICLES is unreachable later.
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final GarageRepository garageRepository;
    private final ServiceOfferRepository serviceOfferRepository;
    private final VehicleClient vehicleClient;
    private final AppointmentClient appointmentClient;
    private final ExternalRefService externalRefs;

    public BookingService(GarageRepository garageRepository,
                          ServiceOfferRepository serviceOfferRepository,
                          VehicleClient vehicleClient,
                          AppointmentClient appointmentClient,
                          ExternalRefService externalRefs) {
        this.garageRepository = garageRepository;
        this.serviceOfferRepository = serviceOfferRepository;
        this.vehicleClient = vehicleClient;
        this.appointmentClient = appointmentClient;
        this.externalRefs = externalRefs;
    }

    @Transactional
    public BookingResult book(UUID garageId, UUID serviceId, long vehicleId,
                              UUID customerId, UUID mechanicId, OffsetDateTime startAt) {
        if (customerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "customerId est obligatoire");
        }
        if (startAt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startAt est obligatoire");
        }

        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Garage introuvable"));
        ServiceOffer offer = serviceOfferRepository.findById(serviceId)
                .filter(o -> o.getGarage().getId().equals(garage.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Service introuvable pour ce garage"));
        if (!Boolean.TRUE.equals(offer.getActive())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Service inactif");
        }

        Mechanic mechanic = selectMechanic(garage, offer.getServiceTypeCode(), mechanicId);

        VehicleDto vehicle;
        try {
            vehicle = vehicleClient.vehicle(vehicleId);
        } catch (FeignException.NotFound e) {
            throw new VehicleNotFoundException(vehicleId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES unavailable for vehicle {}: {}", vehicleId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Vehicle indisponible, réservation impossible");
        }

        ModelDto model = safeModel(vehicle);
        BrandDto brand = model == null ? null : safeBrand(model);
        if (brand == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Impossible de résoudre la marque du véhicule");
        }
        if (!servesBrand(garage, brand.name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce garage ne prend pas en charge la marque " + brand.name());
        }

        OffsetDateTime endAt = startAt.plusMinutes(offer.getDureeMin() == null ? 60 : offer.getDureeMin());

        Long remoteGarageId = externalRefs.remoteId(ExternalRef.Kind.GARAGE, garage.getId());
        Long remoteServiceId = externalRefs.remoteId(ExternalRef.Kind.SERVICE, offer.getId());
        Long remoteMechanicId = mechanic == null ? null
                : externalRefs.remoteId(ExternalRef.Kind.MECHANIC, mechanic.getId());

        CreateAppointmentDto request = new CreateAppointmentDto(
                customerId,
                vehicleId,
                remoteGarageId,
                garage.getOwnerId(),
                remoteServiceId,
                offer.getNom(),
                offer.getPrix(),
                remoteMechanicId,
                startAt.toString(),
                endAt.toString(),
                true,
                new CreateAppointmentDto.VehicleSnapshotDto(brand.name(), model.name(),
                        parseYear(model.year())));

        AppointmentDto created;
        try {
            created = appointmentClient.create(request);
        } catch (FeignException e) {
            if (e.status() == 409 || e.status() == 400 || e.status() == 422) {
                log.info("APPOINTMENT rejected booking for garage {}: {}", garageId, e.status());
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "APPOINTMENT a refusé ce créneau (mécanicien occupé, créneau invalide ou service inconnu)");
            }
            log.warn("APPOINTMENT unavailable for garage {}: {}", garageId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Appointment indisponible, réservation non créée");
        } catch (RuntimeException e) {
            log.warn("APPOINTMENT unavailable for garage {}: {}", garageId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Appointment indisponible, réservation non créée");
        }

        return new BookingResult(
                created.id(), garage.getId().toString(), offer.getId().toString(), vehicleId,
                created.status(), brand.name(), model.name(),
                mechanic == null ? null : mechanic.getId().toString(),
                created.startAt(), created.endAt(), created.price());
    }

    /** Picks the requested mechanic if given, else the first available qualified one. */
    private Mechanic selectMechanic(Garage garage, String serviceTypeCode, UUID mechanicId) {
        List<Mechanic> candidates = garage.getMechanics() == null ? List.of() : garage.getMechanics();
        if (mechanicId != null) {
            return candidates.stream()
                    .filter(m -> m.getId().equals(mechanicId))
                    .filter(m -> Boolean.TRUE.equals(m.getDisponible()))
                    .filter(m -> m.isQualifiedFor(serviceTypeCode))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "Le mécanicien demandé est indisponible ou non qualifié pour " + serviceTypeCode));
        }
        return candidates.stream()
                .filter(m -> Boolean.TRUE.equals(m.getDisponible()))
                .filter(m -> m.isQualifiedFor(serviceTypeCode))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Aucun mécanicien qualifié disponible pour " + serviceTypeCode));
    }

    private static Integer parseYear(String year) {
        if (year == null) {
            return null;
        }
        try {
            return Integer.valueOf(year.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private ModelDto safeModel(VehicleDto vehicle) {
        if (vehicle == null || vehicle.modelId() == null) {
            return null;
        }
        try {
            return vehicleClient.model(vehicle.modelId());
        } catch (RuntimeException e) {
            log.warn("VEHICLES model {} unavailable: {}", vehicle.modelId(), e.toString());
            return null;
        }
    }

    private BrandDto safeBrand(ModelDto model) {
        if (model.brandId() == null) {
            return null;
        }
        try {
            return vehicleClient.brand(model.brandId());
        } catch (RuntimeException e) {
            log.warn("VEHICLES brand {} unavailable: {}", model.brandId(), e.toString());
            return null;
        }
    }

    private boolean servesBrand(Garage garage, String brandName) {
        if (garage.getMarques() == null || garage.getMarques().isEmpty()) {
            return true;
        }
        if (brandName == null) {
            return false;
        }
        String wanted = brandName.trim().toLowerCase(Locale.ROOT);
        return garage.getMarques().stream()
                .filter(m -> m != null)
                .map(m -> m.trim().toLowerCase(Locale.ROOT))
                .anyMatch(wanted::equals);
    }
}
