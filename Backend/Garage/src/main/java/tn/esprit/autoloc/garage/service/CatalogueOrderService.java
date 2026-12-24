package tn.esprit.autoloc.garage.service;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.client.ListingsClient;
import tn.esprit.autoloc.garage.client.OrderClient;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.CheckoutItemRequestDto;
import tn.esprit.autoloc.garage.client.dto.CheckoutOrderRequestDto;
import tn.esprit.autoloc.garage.client.dto.CheckoutOrderResponseDto;
import tn.esprit.autoloc.garage.client.dto.ListingDto;
import tn.esprit.autoloc.garage.client.dto.ListingPageDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.PartsOrder;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.PartsOrderRepository;
import tn.esprit.autoloc.garage.web.dto.PartsOrderResult;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Listings-based pairing: a garage orders a part it discovered from the catalogue.
 *
 * <p>Garage resolves the listing from LISTINGS (price, title, seller), verifies it
 * actually fits the vehicle's brand/model/year, checks the garage serves that
 * brand, then hands the purchase to ORDER's Saga checkout
 * ({@code POST /api/orders/checkout}). That endpoint reserves the stock in
 * LISTINGS, charges PAYMENT against the real order, and compensates on failure.
 * Garage never sends a synthetic order id to PAYMENT: PAYMENT now validates the
 * order and its reserved listings.
 */
@Service
public class CatalogueOrderService {

    private static final Logger log = LoggerFactory.getLogger(CatalogueOrderService.class);
    private static final Set<String> PAYMENT_METHODS = Set.of("CASH", "CARD", "ONLINE");

    private final GarageRepository garageRepository;
    private final PartsOrderRepository partsOrderRepository;
    private final VehicleClient vehicleClient;
    private final ListingsClient listingsClient;
    private final OrderClient orderClient;

    public CatalogueOrderService(GarageRepository garageRepository,
                                 PartsOrderRepository partsOrderRepository,
                                 VehicleClient vehicleClient,
                                 ListingsClient listingsClient,
                                 OrderClient orderClient) {
        this.garageRepository = garageRepository;
        this.partsOrderRepository = partsOrderRepository;
        this.vehicleClient = vehicleClient;
        this.listingsClient = listingsClient;
        this.orderClient = orderClient;
    }

    public PartsOrderResult orderFromCatalogue(UUID garageId, long vehicleId, UUID buyerId,
                                               long listingId, int quantity, UUID sellerIdOverride) {
        return orderFromCatalogue(garageId, vehicleId, buyerId, listingId, quantity,
                sellerIdOverride, "CARD");
    }

    @Transactional
    public PartsOrderResult orderFromCatalogue(UUID garageId, long vehicleId, UUID buyerId,
                                               long listingId, int quantity, UUID sellerIdOverride,
                                               String paymentMethod) {
        if (quantity < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity doit être au moins 1");
        }
        if (buyerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "buyerId est obligatoire");
        }
        String method = paymentMethod == null ? "CARD" : paymentMethod.trim().toUpperCase(Locale.ROOT);
        if (!PAYMENT_METHODS.contains(method)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "paymentMethod doit être CASH, CARD ou ONLINE");
        }

        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Garage introuvable"));

        VehicleDto vehicle = resolveVehicle(vehicleId);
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

        ListingDto listing = resolveListing(listingId);
        if (Boolean.FALSE.equals(listing.visible())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Annonce non visible");
        }
        if (!listing.fits(brand.name(), model.name(), parseYear(model.year()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette pièce ne correspond pas au véhicule " + brand.name() + " " + model.name());
        }
        if (listing.availableStock() < quantity) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Stock insuffisant: " + listing.availableStock() + " disponible(s)");
        }
        if (listing.prix() == null || listing.prix().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Annonce sans prix valide");
        }

        UUID sellerId = sellerIdOverride != null ? sellerIdOverride : asUuid(listing.sellerId());
        if (sellerId == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "LISTINGS expose sellerId '" + listing.sellerId()
                            + "' (non UUID) alors qu'ORDER exige un UUID: fournissez sellerId");
        }

        PartsOrder partsOrder = new PartsOrder();
        partsOrder.setGarageId(garageId);
        partsOrder.setVehicleId(vehicleId);
        partsOrder.setBuyerId(buyerId);
        partsOrder.setListingId(listing.id());
        partsOrder.setTitleSnapshot(listing.titre());
        partsOrder.setSellerId(sellerId);
        partsOrder.setUnitPrice(listing.prix());
        partsOrder.setQuantity(quantity);
        partsOrder.setTotalAmount(listing.prix().multiply(java.math.BigDecimal.valueOf(quantity)));
        partsOrder.setBrandName(brand.name());
        partsOrder.setModelName(model.name());
        partsOrder = partsOrderRepository.saveAndFlush(partsOrder);

        try {
            CheckoutOrderResponseDto response = orderClient.checkout(new CheckoutOrderRequestDto(
                    buyerId, method, List.of(new CheckoutItemRequestDto(listing.id(), quantity))));
            if (response == null || response.order() == null || response.order().id() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ORDER a renvoyé une réponse vide");
            }
            partsOrder.setOrderId(response.order().id());
            String outcome = response.sagaOutcome();
            boolean paid = "COMPLETED".equalsIgnoreCase(outcome);
            partsOrder.setStatus(paid ? PartsOrder.Status.CREATED : PartsOrder.Status.FAILED);
            if (!paid) {
                partsOrder.setFailureReason("Paiement non accepté (" + outcome + ")");
            }
        } catch (FeignException e) {
            if (e.status() == 400 || e.status() == 409) {
                partsOrder.setStatus(PartsOrder.Status.FAILED);
                partsOrder.setFailureReason("ORDER a refusé la commande");
                partsOrderRepository.save(partsOrder);
                throw new ResponseStatusException(HttpStatus.CONFLICT, "ORDER a refusé la commande");
            }
            fail(partsOrder, e);
        } catch (RuntimeException e) {
            fail(partsOrder, e);
        }

        return new PartsOrderResult(partsOrder.getId(), garageId.toString(), vehicleId,
                brand.name(), model.name(), partsOrder.getOrderId(),
                partsOrder.getStatus() == PartsOrder.Status.CREATED ? "PAID" : "FAILED",
                partsOrder.getTitleSnapshot(), partsOrder.getUnitPrice(), partsOrder.getQuantity(),
                partsOrder.getTotalAmount(), partsOrder.getStatus().name(), partsOrder.getFailureReason());
    }

    /** Lists catalogue items that fit the vehicle, filtered here because LISTINGS ignores the year. */
    public List<ListingDto> catalogueFor(UUID garageId, long vehicleId, String categorie) {
        garageRepository.findById(garageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Garage introuvable"));

        VehicleDto vehicle = resolveVehicle(vehicleId);
        ModelDto model = safeModel(vehicle);
        BrandDto brand = model == null ? null : safeBrand(model);
        if (brand == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Impossible de résoudre la marque du véhicule");
        }

        ListingPageDto page;
        try {
            page = listingsClient.search(categorie == null || categorie.isBlank() ? null : categorie, null, 0, 100);
        } catch (RuntimeException e) {
            log.warn("LISTINGS unavailable: {}", e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Listings indisponible");
        }

        Integer year = parseYear(model.year());
        return (page == null || page.content() == null ? List.<ListingDto>of() : page.content())
                .stream()
                .filter(l -> !Boolean.FALSE.equals(l.visible()))
                .filter(l -> l.fits(brand.name(), model.name(), year))
                .filter(l -> l.availableStock() > 0)
                .toList();
    }

    private VehicleDto resolveVehicle(long vehicleId) {
        try {
            return vehicleClient.vehicle(vehicleId);
        } catch (FeignException.NotFound e) {
            throw new VehicleNotFoundException(vehicleId);
        } catch (RuntimeException e) {
            log.warn("VEHICLES unavailable for vehicle {}: {}", vehicleId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Vehicle indisponible");
        }
    }

    private ListingDto resolveListing(long listingId) {
        try {
            ListingDto listing = listingsClient.byId(listingId);
            if (listing == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Annonce introuvable");
            }
            return listing;
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Annonce introuvable");
        } catch (RuntimeException e) {
            log.warn("LISTINGS unavailable for listing {}: {}", listingId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service Listings indisponible");
        }
    }

    private void fail(PartsOrder partsOrder, RuntimeException e) {
        log.warn("ORDER unavailable for parts order {}: {}", partsOrder.getId(), e.toString());
        partsOrder.setStatus(PartsOrder.Status.FAILED);
        partsOrder.setFailureReason("ORDER indisponible");
        partsOrderRepository.save(partsOrder);
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Service Order indisponible, commande non créée");
    }

    private static UUID asUuid(String value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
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
