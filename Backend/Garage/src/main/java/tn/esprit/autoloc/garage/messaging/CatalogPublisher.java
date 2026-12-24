package tn.esprit.autoloc.garage.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.autoloc.garage.config.RabbitConfig;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.ServiceOffer;
import tn.esprit.autoloc.garage.repository.GarageRepository;
import tn.esprit.autoloc.garage.repository.ServiceOfferRepository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Async feature 3: a catalog change is published to whoever cares about pricing
 * (notification, search, billing) without Garage knowing who they are.
 *
 * The state transition itself also lives here so the outbox row and the price
 * update share one transaction: either both happen or neither does.
 */
@Service
public class CatalogPublisher {

    private static final Logger log = LoggerFactory.getLogger(CatalogPublisher.class);

    private final GarageRepository garageRepository;
    private final ServiceOfferRepository serviceOfferRepository;
    private final OutboxWriter outboxWriter;

    public CatalogPublisher(GarageRepository garageRepository,
                            ServiceOfferRepository serviceOfferRepository,
                            OutboxWriter outboxWriter) {
        this.garageRepository = garageRepository;
        this.serviceOfferRepository = serviceOfferRepository;
        this.outboxWriter = outboxWriter;
    }

    /** Applies a price change and records the event in the same transaction. */
    @Transactional
    public ServiceOffer updatePrice(UUID garageId, UUID serviceId, BigDecimal newPrice, Integer newDurationMin) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Garage introuvable"));
        ServiceOffer offer = serviceOfferRepository.findById(serviceId)
                .filter(o -> o.getGarage().getId().equals(garage.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service introuvable pour ce garage"));

        BigDecimal oldPrice = offer.getPrix();
        Integer oldDuration = offer.getDureeMin();
        offer.setPrix(newPrice);
        if (newDurationMin != null) {
            offer.setDureeMin(newDurationMin);
        }
        ServiceOffer saved = serviceOfferRepository.save(offer);

        Map<String, Object> payload = new HashMap<>();
        payload.put("garageId", garage.getId().toString());
        payload.put("serviceId", saved.getId().toString());
        payload.put("serviceTypeCode", saved.getServiceTypeCode());
        payload.put("nom", saved.getNom());
        payload.put("oldPrice", oldPrice);
        payload.put("newPrice", saved.getPrix());
        payload.put("oldDurationMin", oldDuration);
        payload.put("newDurationMin", saved.getDureeMin());

        UUID eventId = outboxWriter.append(RabbitConfig.RK_CATALOG_CHANGED, "GARAGE_SERVICE_UPDATED", payload);
        log.debug("Queued GARAGE_SERVICE_UPDATED {} for service {}", eventId, saved.getId());
        return saved;
    }
}
