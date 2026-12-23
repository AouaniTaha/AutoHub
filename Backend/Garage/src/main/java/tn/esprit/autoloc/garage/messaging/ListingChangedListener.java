package tn.esprit.autoloc.garage.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.garage.config.AsyncTokenContext;
import tn.esprit.autoloc.garage.config.RabbitConfig;
import tn.esprit.autoloc.garage.domain.PartsOrder;
import tn.esprit.autoloc.garage.repository.PartsOrderRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Async feature: a catalogue change invalidates garage part purchases that were
 * placed against the old listing.
 *
 * <p>When a part is withdrawn or runs out of stock, any created garage parts
 * order referring to that listing can no longer be fulfilled. Garage flags those
 * orders as {@code CANCELLED} instead of letting them look live, and the state
 * transition is idempotent.
 *
 * <p>Consumes {@code listing.changed} published by ORDER. An event without a
 * listing id is rejected so it is not silently lost.
 */
@Component
public class ListingChangedListener {

    private static final Logger log = LoggerFactory.getLogger(ListingChangedListener.class);

    private final PartsOrderRepository partsOrderRepository;
    private final ProcessedEventRepository processedRepository;
    private final ObjectMapper objectMapper;

    public ListingChangedListener(PartsOrderRepository partsOrderRepository,
                                  ProcessedEventRepository processedRepository,
                                  ObjectMapper objectMapper) {
        this.partsOrderRepository = partsOrderRepository;
        this.processedRepository = processedRepository;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_LISTING_CHANGED)
    @Transactional
    public void onMessage(Message message) throws Exception {
        Object authHeader = message.getMessageProperties().getHeaders().get("Authorization");
        AsyncTokenContext.set(authHeader == null ? null : authHeader.toString());
        try {
            handle(message);
        } finally {
            AsyncTokenContext.clear();
        }
    }

    private void handle(Message message) throws Exception {
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("listing.changed received: {}", body);

        Map<String, Object> payload = EventPayload.parse(objectMapper, body);
        Long listingId = EventPayload.asLong(payload.get("listingId"));
        if (listingId == null) {
            throw new IllegalArgumentException("listing.changed without listingId: " + body);
        }

        UUID eventId = EventPayload.uuid(payload.get("eventId"));
        if (eventId != null) {
            if (processedRepository.existsById(eventId)) {
                log.debug("Duplicate listing.changed {} ignored", eventId);
                return;
            }
            processedRepository.save(new ProcessedEvent(eventId, "LISTING_CHANGED", Instant.now()));
        }

        boolean active = !Boolean.FALSE.equals(payload.get("active"));
        Integer available = EventPayload.asInt(payload.get("availableStock"));
        if (active && (available == null || available > 0)) {
            log.info("listing.changed {} : annonce toujours disponible, aucune annulation", listingId);
            return;
        }

        List<PartsOrder> affected = partsOrderRepository.findByListingId(listingId).stream()
                .filter(p -> p.getStatus() == PartsOrder.Status.CREATED)
                .toList();

        int cancelled = 0;
        for (PartsOrder order : affected) {
            order.setStatus(PartsOrder.Status.CANCELLED);
            order.setFailureReason("Annonce " + listingId + " retirée ou en rupture");
            partsOrderRepository.save(order);
            cancelled++;
        }
        log.info("listing.changed {} : {} commande(s) annulée(s)", listingId, cancelled);
    }
}
