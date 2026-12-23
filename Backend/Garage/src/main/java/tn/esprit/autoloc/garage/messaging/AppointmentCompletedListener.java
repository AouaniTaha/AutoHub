package tn.esprit.autoloc.garage.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.garage.client.AppointmentClient;
import tn.esprit.autoloc.garage.client.dto.AppointmentDto;
import tn.esprit.autoloc.garage.config.AsyncTokenContext;
import tn.esprit.autoloc.garage.config.RabbitConfig;
import tn.esprit.autoloc.garage.domain.ExternalRef;
import tn.esprit.autoloc.garage.domain.GarageActivity;
import tn.esprit.autoloc.garage.repository.GarageActivityRepository;
import tn.esprit.autoloc.garage.service.ExternalRefService;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Async feature 1: a completed appointment rolls up into garage activity.
 *
 * <p>APPOINTMENT publishes only {@code appointmentId} and {@code status}, so the
 * garage and service are resolved by reading the appointment back. That read is
 * what makes the event usable: without it the event says nothing about which
 * garage did the work.
 *
 * <p>Idempotent on {@code eventId} when present, and always idempotent on the
 * appointment id (a repeated completion cannot double-count).
 */
@Component
public class AppointmentCompletedListener {

    private static final Logger log = LoggerFactory.getLogger(AppointmentCompletedListener.class);

    private final GarageActivityRepository activityRepository;
    private final ProcessedEventRepository processedRepository;
    private final AppointmentClient appointmentClient;
    private final ExternalRefService externalRefs;
    private final ObjectMapper objectMapper;

    public AppointmentCompletedListener(GarageActivityRepository activityRepository,
                                        ProcessedEventRepository processedRepository,
                                        AppointmentClient appointmentClient,
                                        ExternalRefService externalRefs,
                                        ObjectMapper objectMapper) {
        this.activityRepository = activityRepository;
        this.processedRepository = processedRepository;
        this.appointmentClient = appointmentClient;
        this.externalRefs = externalRefs;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_COMPLETED)
    @Transactional
    public void onMessage(Message message) {
        handle(message, GarageActivity.Kind.COMPLETED, "APPOINTMENT_COMPLETED");
    }

    void handle(Message message, GarageActivity.Kind kind, String eventType) {
        Object authHeader = message.getMessageProperties().getHeaders().get("Authorization");
        AsyncTokenContext.set(authHeader == null ? null : authHeader.toString());
        try {
            handleWithContext(message, kind, eventType);
        } finally {
            AsyncTokenContext.clear();
        }
    }

    void handleWithContext(Message message, GarageActivity.Kind kind, String eventType) {
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("{} received: {}", eventType, body);

        Map<String, Object> payload = EventPayload.parse(objectMapper, body);
        UUID appointmentId = EventPayload.uuid(payload.get("appointmentId"));
        if (appointmentId == null) {
            throw new IllegalArgumentException(eventType + " without appointmentId: " + body);
        }

        UUID eventId = EventPayload.uuid(payload.get("eventId"));
        if (eventId != null && processedRepository.existsById(eventId)) {
            log.debug("Duplicate {} {} ignored", eventType, eventId);
            return;
        }
        if (activityRepository.findByAppointmentIdAndKind(appointmentId, kind).isPresent()) {
            log.debug("{} already recorded for appointment {}", kind, appointmentId);
            return;
        }

        GarageActivity activity = new GarageActivity();
        activity.setId(UUID.randomUUID());
        activity.setEventId(eventId == null ? UUID.randomUUID() : eventId);
        activity.setAppointmentId(appointmentId);
        activity.setKind(kind);
        activity.setOccurredAt(Instant.now());
        enrich(activity, appointmentId, kind);

        activityRepository.save(activity);
        if (eventId != null) {
            processedRepository.save(new ProcessedEvent(eventId, eventType, Instant.now()));
        }
        log.info("{} recorded for appointment {} (garage {})", kind, appointmentId, activity.getGarageId());
    }

    /** APPOINTMENT sends no garageId, so it is read back and mapped to our UUID. */
    private void enrich(GarageActivity activity, UUID appointmentId, GarageActivity.Kind kind) {
        try {
            AppointmentDto appointment = appointmentClient.byId(appointmentId);
            if (appointment == null) {
                return;
            }
            activity.setGarageId(externalRefs.localId(ExternalRef.Kind.GARAGE, appointment.garageId()));
            activity.setServiceTypeCode(appointment.serviceName());
        } catch (RuntimeException e) {
            log.warn("Could not enrich {} for appointment {}: {}", kind, appointmentId, e.toString());
        }
    }
}
