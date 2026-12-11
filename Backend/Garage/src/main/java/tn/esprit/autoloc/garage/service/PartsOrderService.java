package tn.esprit.autoloc.garage.service;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.OrderClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.CreateOrderRequestDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.OrderDto;
import tn.esprit.autoloc.garage.client.dto.OrderItemRequestDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.PartsOrder;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.PartsOrderRepository;
import tn.esprit.autoloc.garage.web.dto.PartsOrderResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Second two-service synchronous feature: a garage orders a part for a vehicle.
 *
 * <p>Garage owns the decision that the request is legitimate — the garage must
 * serve the vehicle's brand — and normalises the part reference before handing
 * the purchase to ORDER. ORDER owns the order record and its lifecycle.
 */
@Service
public class PartsOrderService {

    private static final Logger log = LoggerFactory.getLogger(PartsOrderService.class);

    private final GarageRepository garageRepository;
    private final PartsOrderRepository partsOrderRepository;
    private final VehicleClient vehicleClient;
    private final OrderClient orderClient;

    public PartsOrderService(GarageRepository garageRepository,
                             PartsOrderRepository partsOrderRepository,
                             VehicleClient vehicleClient,
                             OrderClient orderClient) {
        this.garageRepository = garageRepository;
        this.partsOrderRepository = partsOrderRepository;
        this.vehicleClient = vehicleClient;
        this.orderClient = orderClient;
    }

    @Transactional
    public PartsOrderResult orderPart(UUID garageId, long vehicleId, UUID buyerId,
                                      Long listingId, String title, UUID sellerId,
                                      BigDecimal unitPrice, int quantity) {
        if (listingId == null || listingId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "listingId est obligatoire");
        }
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title est obligatoire");
        }
        if (sellerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sellerId est obligatoire");
        }
        if (unitPrice == null || unitPrice.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unitPrice doit être strictement positif");
        }
        if (quantity < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity doit être au moins 1");
        }

        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Garage introuvable"));

        VehicleDto vehicle;
        try {
            vehicle = vehicleClient.vehicle(vehicleId);
        } catch (FeignException.NotFound e) {
            throw new VehicleNotFoundException(vehicleId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES unavailable for vehicle {}: {}", vehicleId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Vehicle indisponible, commande impossible");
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

        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));

        PartsOrder partsOrder = new PartsOrder();
        partsOrder.setGarageId(garageId);
        partsOrder.setVehicleId(vehicleId);
        partsOrder.setBuyerId(buyerId);
        partsOrder.setListingId(listingId);
        partsOrder.setTitleSnapshot(title.trim());
        partsOrder.setSellerId(sellerId);
        partsOrder.setUnitPrice(unitPrice);
        partsOrder.setQuantity(quantity);
        partsOrder.setTotalAmount(total);
        partsOrder.setBrandName(brand.name());
        partsOrder.setModelName(model.name());
        partsOrder = partsOrderRepository.saveAndFlush(partsOrder);

        // The seller reference is taken from the caller because the deployed LISTINGS
        // service still types sellerId as String while ORDER requires a UUID.
        OrderItemRequestDto item = new OrderItemRequestDto(
                listingId, partsOrder.getTitleSnapshot(), sellerId, unitPrice, quantity);

        try {
            OrderDto order = orderClient.create(
                    new CreateOrderRequestDto(buyerId, List.of(item)));
            partsOrder.setOrderId(order.id());
            partsOrder.setStatus(PartsOrder.Status.CREATED);
        } catch (FeignException e) {
            if (e.status() == 400) {
                partsOrder.setStatus(PartsOrder.Status.FAILED);
                partsOrder.setFailureReason("ORDER a refusé la commande (données invalides)");
                partsOrderRepository.save(partsOrder);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "ORDER a refusé la commande");
            }
            log.warn("ORDER unavailable for parts order {}: {}", partsOrder.getId(), e.toString());
            partsOrder.setStatus(PartsOrder.Status.FAILED);
            partsOrder.setFailureReason("ORDER indisponible");
            partsOrderRepository.save(partsOrder);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Order indisponible, commande non créée");
        } catch (RuntimeException e) {
            log.warn("ORDER unavailable for parts order {}: {}", partsOrder.getId(), e.toString());
            partsOrder.setStatus(PartsOrder.Status.FAILED);
            partsOrder.setFailureReason("ORDER indisponible");
            partsOrderRepository.save(partsOrder);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Order indisponible, commande non créée");
        }

        return toResult(partsOrderRepository.save(partsOrder));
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

    private PartsOrderResult toResult(PartsOrder p) {
        return new PartsOrderResult(p.getId(), p.getGarageId().toString(), p.getVehicleId(),
                p.getBrandName(), p.getModelName(), p.getOrderId(),
                p.getOrderId() == null ? null : "PENDING",
                p.getTitleSnapshot(), p.getUnitPrice(), p.getQuantity(), p.getTotalAmount(),
                p.getStatus().name(), p.getFailureReason());
    }
}
