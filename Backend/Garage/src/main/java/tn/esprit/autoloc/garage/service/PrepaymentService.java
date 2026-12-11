package tn.esprit.autoloc.garage.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.PaymentClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.PaymentDto;
import tn.esprit.autoloc.garage.client.dto.PaymentRequestDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.Prepayment;
import tn.esprit.autoloc.garage.domain.ServiceOffer;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.PrepaymentRepository;
import tn.esprit.autoloc.garage.repository.ServiceOfferRepository;
import tn.esprit.autoloc.garage.web.dto.PrepaymentResult;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Two-service synchronous feature: prepay a service, with the price decided by
 * Garage and the charge executed by PAYMENT.
 *
 * <p>Garage owns two decisions PAYMENT cannot make: the service must belong to
 * the garage, and the garage must serve the brand of the vehicle being repaired.
 * The amount always comes from the stored {@link ServiceOffer}, never from the
 * caller — a client cannot choose what it pays.
 */
@Service
public class PrepaymentService {

    private static final Logger log = LoggerFactory.getLogger(PrepaymentService.class);
    private static final Set<String> METHODS = Set.of("CASH", "CARD", "ONLINE");
    private static final String CURRENCY = "TND";

    private final GarageRepository garageRepository;
    private final ServiceOfferRepository serviceOfferRepository;
    private final PrepaymentRepository prepaymentRepository;
    private final VehicleClient vehicleClient;
    private final PaymentClient paymentClient;
    private final ObjectMapper objectMapper;

    public PrepaymentService(GarageRepository garageRepository,
                             ServiceOfferRepository serviceOfferRepository,
                             PrepaymentRepository prepaymentRepository,
                             VehicleClient vehicleClient,
                             PaymentClient paymentClient,
                             ObjectMapper objectMapper) {
        this.garageRepository = garageRepository;
        this.serviceOfferRepository = serviceOfferRepository;
        this.prepaymentRepository = prepaymentRepository;
        this.vehicleClient = vehicleClient;
        this.paymentClient = paymentClient;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PrepaymentResult prepay(UUID garageId, UUID serviceId, long vehicleId, UUID buyerId,
                                   String method, boolean simulateFailure) {
        return prepay(garageId, serviceId, vehicleId, buyerId, method, simulateFailure, null);
    }

    @Transactional
    public PrepaymentResult prepay(UUID garageId, UUID serviceId, long vehicleId, UUID buyerId,
                                   String method, boolean simulateFailure, Long listingId) {
        String normalizedMethod = method == null ? "" : method.trim().toUpperCase(Locale.ROOT);
        if (!METHODS.contains(normalizedMethod)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "method doit être CASH, CARD ou ONLINE");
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

        VehicleDto vehicle;
        try {
            vehicle = vehicleClient.vehicle(vehicleId);
        } catch (FeignException.NotFound e) {
            throw new VehicleNotFoundException(vehicleId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES unavailable for vehicle {}: {}", vehicleId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Vehicle indisponible, prépaiement impossible");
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

        // Replay of an already settled prepayment: return it instead of charging twice.
        Prepayment existing = prepaymentRepository
                .findByGarageIdAndServiceIdAndVehicleId(garageId, serviceId, vehicleId)
                .orElse(null);
        if (existing != null && existing.getStatus() == Prepayment.Status.SUCCEEDED) {
            return toResult(existing, true);
        }

        Prepayment prepayment = existing != null ? existing : new Prepayment();
        prepayment.setGarageId(garageId);
        prepayment.setServiceId(serviceId);
        prepayment.setVehicleId(vehicleId);
        prepayment.setListingId(listingId);
        prepayment.setBuyerId(buyerId);
        prepayment.setAmount(offer.getPrix());
        prepayment.setCurrency(CURRENCY);
        prepayment.setMethod(normalizedMethod);
        prepayment.setBrandName(brand.name());
        prepayment.setModelName(model.name());
        prepayment.setStatus(Prepayment.Status.PENDING);
        prepayment.setFailureReason(null);
        prepayment = prepaymentRepository.saveAndFlush(prepayment);

        PaymentRequestDto request = new PaymentRequestDto(
                prepayment.getId(),
                buyerId,
                prepayment.getAmount(),
                CURRENCY,
                normalizedMethod,
                "garage-prepay:" + prepayment.getId(),
                simulateFailure,
                false);

        PaymentDto payment;
        try {
            payment = paymentClient.create(request);
        } catch (FeignException.Conflict e) {
            prepayment.setStatus(Prepayment.Status.FAILED);
            prepayment.setFailureReason("PAYMENT a refusé le débit");
            prepaymentRepository.save(prepayment);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "PAYMENT a refusé ce débit (commande déjà payée ou clé réutilisée)");
        } catch (FeignException e) {
            // PAYMENT answers 402 Payment Required for a declined charge: that is a
            // business outcome, not an outage, and must be reported as FAILED.
            if (e.status() == 402) {
                payment = parseDeclined(e);
            } else {
                log.warn("PAYMENT unavailable for prepayment {}: {}", prepayment.getId(), e.toString());
                prepayment.setStatus(Prepayment.Status.FAILED);
                prepayment.setFailureReason("PAYMENT indisponible");
                prepaymentRepository.save(prepayment);
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Service Payment indisponible, prépaiement non confirmé");
            }
        } catch (RuntimeException e) {
            log.warn("PAYMENT unavailable for prepayment {}: {}", prepayment.getId(), e.toString());
            prepayment.setStatus(Prepayment.Status.FAILED);
            prepayment.setFailureReason("PAYMENT indisponible");
            prepaymentRepository.save(prepayment);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Payment indisponible, prépaiement non confirmé");
        }

        prepayment.setPaymentId(payment.id());
        prepayment.setStatus("SUCCESS".equals(payment.status())
                ? Prepayment.Status.SUCCEEDED
                : Prepayment.Status.FAILED);
        if (prepayment.getStatus() == Prepayment.Status.FAILED) {
            prepayment.setFailureReason(payment.failureReason() == null
                    ? "Paiement refusé" : payment.failureReason());
        }
        return toResult(prepaymentRepository.save(prepayment), false);
    }

    private PaymentDto parseDeclined(FeignException e) {
        try {
            return objectMapper.readValue(e.contentUTF8(), PaymentDto.class);
        } catch (Exception parseFailure) {
            log.warn("Could not parse PAYMENT 402 body: {}", parseFailure.toString());
            return new PaymentDto(null, null, null, null, null, null,
                    "FAILED", "Paiement refusé", null, null);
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

    private PrepaymentResult toResult(Prepayment p, boolean replayed) {
        return new PrepaymentResult(p.getId(), p.getGarageId().toString(), p.getServiceId().toString(),
                p.getVehicleId(), p.getBuyerId(), p.getAmount(), p.getCurrency(), p.getMethod(),
                p.getStatus().name(), p.getPaymentId(), p.getBrandName(), p.getModelName(),
                p.getFailureReason(), replayed);
    }
}
