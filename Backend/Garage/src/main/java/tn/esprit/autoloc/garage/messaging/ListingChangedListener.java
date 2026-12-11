package tn.esprit.autoloc.garage.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.garage.config.RabbitConfig;
import tn.esprit.autoloc.garage.domain.Prepayment;
import tn.esprit.autoloc.garage.repository.PrepaymentRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Async feature 3: a catalogue change invalidates garage prepayments that were
 * priced from the old listing.
 *
 * <p>When a part's price or availability changes, any prepayment referring to that
 * listing is no longer trustworthy: the customer was quoted against stale data.
 * Garage flags those prepayments instead of silently honouring them, and the
 * operation is idempotent because it is a state transition, not an increment.
 *
 * <p>Consumes the {@code listing.changed} event published by ORDER/LISTINGS.
 * An event without a listing id is rejected so it dead-letters rather than
 * poisoning the queue.
 */
@Component
public class ListingChangedListener {

    private static final Logger log = LoggerFactory.getLogger(ListingChangedListener.class);

    private final PrepaymentRepository prepaymentRepository;
    private final ProcessedEventRepository processedRepository;
    private final ObjectMapper objectMapper;

    public ListingChangedListener(PrepaymentRepository prepaymentRepository,
                                  ProcessedEventRepository processedRepository,
                                  ObjectMapper objectMapper) {
        this.prepaymentRepository = prepaymentRepository;
        this.processedRepository = processedRepository;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_LISTING_CHANGED)
    @Transactional
    public void onMessage(Message message) throws Exception {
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

        List<Prepayment> affected = prepaymentRepository.findAll().stream()
                .filter(p -> p.getStatus() == Prepayment.Status.SUCCEEDED)
                .toList();

        int invalidated = 0;
        for (Prepayment prepayment : affected) {
            if (prepayment.getListingId() == null || !prepayment.getListingId().equals(listingId)) {
                continue;
            }
            if (!active || (available != null && available <= 0)) {
                prepayment.setStatus(Prepayment.Status.REFUNDED);
                prepayment.setFailureReason("Annonce " + listingId + " retirée ou en rupture");
                prepaymentRepository.save(prepayment);
                invalidated++;
            }
        }
        log.info("listing.changed {} : {} prépaiement(s) invalidé(s)", listingId, invalidated);
    }

}
