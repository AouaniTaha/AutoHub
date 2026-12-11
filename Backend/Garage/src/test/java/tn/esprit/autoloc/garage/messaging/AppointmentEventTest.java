package tn.esprit.autoloc.garage.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.autoloc.garage.client.AppointmentClient;
import tn.esprit.autoloc.garage.client.dto.AppointmentDto;
import tn.esprit.autoloc.garage.domain.ExternalRef;
import tn.esprit.autoloc.garage.domain.GarageActivity;
import tn.esprit.autoloc.garage.repository.GarageActivityRepository;
import tn.esprit.autoloc.garage.service.ExternalRefService;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppointmentEventTest {

    private GarageActivityRepository activityRepository;
    private ProcessedEventRepository processedRepository;
    private AppointmentClient appointmentClient;
    private ExternalRefService externalRefs;
    private ObjectMapper mapper;
    private AppointmentCompletedListener listener;

    private final UUID appointmentId = UUID.randomUUID();
    private final UUID garageId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        activityRepository = mock(GarageActivityRepository.class);
        processedRepository = mock(ProcessedEventRepository.class);
        appointmentClient = mock(AppointmentClient.class);
        externalRefs = mock(ExternalRefService.class);
        mapper = new ObjectMapper().findAndRegisterModules();
        listener = new AppointmentCompletedListener(activityRepository, processedRepository,
                appointmentClient, externalRefs, mapper);

        when(activityRepository.findByAppointmentIdAndKind(any(), any())).thenReturn(Optional.empty());
        when(appointmentClient.byId(appointmentId)).thenReturn(new AppointmentDto(
                appointmentId, UUID.randomUUID(), 1L, 10L, null, 7L, "Vidange",
                new java.math.BigDecimal("80.00"), 3L, null,
                "2026-04-15T09:00:00Z", "2026-04-15T09:45:00Z", "COMPLETED", true, null));
        when(externalRefs.localId(ExternalRef.Kind.GARAGE, 10L)).thenReturn(garageId);
    }

    @Test
    void completedEventEnrichesGarageFromAppointment() {
        // The real APPOINTMENT payload: only appointmentId + status.
        listener.onMessage(msg("{\"appointmentId\":\"" + appointmentId + "\",\"status\":\"COMPLETED\"}"));

        verify(appointmentClient).byId(appointmentId);
        verify(activityRepository).save(org.mockito.ArgumentMatchers.argThat(
                a -> a.getKind() == GarageActivity.Kind.COMPLETED
                        && garageId.equals(a.getGarageId())
                        && appointmentId.equals(a.getAppointmentId())));
    }

    @Test
    void repeatedCompletionIsNotRecordedTwice() {
        when(activityRepository.findByAppointmentIdAndKind(appointmentId, GarageActivity.Kind.COMPLETED))
                .thenReturn(Optional.of(new GarageActivity()));

        listener.onMessage(msg("{\"appointmentId\":\"" + appointmentId + "\",\"status\":\"COMPLETED\"}"));

        verify(activityRepository, never()).save(any());
    }

    @Test
    void duplicateEventIdIsIgnored() {
        UUID eventId = UUID.randomUUID();
        when(processedRepository.existsById(eventId)).thenReturn(true);

        listener.onMessage(msg("{\"eventId\":\"" + eventId + "\",\"appointmentId\":\""
                + appointmentId + "\",\"status\":\"COMPLETED\"}"));

        verify(activityRepository, never()).save(any());
    }

    @Test
    void cancelledEventIsRecordedAsCancelled() {
        listener.handle(msg("{\"appointmentId\":\"" + appointmentId + "\",\"status\":\"CANCELLED\"}"),
                GarageActivity.Kind.CANCELLED, "APPOINTMENT_CANCELLED");

        verify(activityRepository).save(org.mockito.ArgumentMatchers.argThat(
                a -> a.getKind() == GarageActivity.Kind.CANCELLED));
    }

    @Test
    void eventWithoutAppointmentIdIsRejected() {
        assertThatThrownBy(() -> listener.onMessage(msg("{\"status\":\"COMPLETED\"}")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(activityRepository, never()).save(any());
    }

    @Test
    void enrichmentFailureStillRecordsTheActivity() {
        when(appointmentClient.byId(appointmentId)).thenThrow(new RuntimeException("APPOINTMENT down"));

        listener.onMessage(msg("{\"appointmentId\":\"" + appointmentId + "\",\"status\":\"COMPLETED\"}"));

        verify(activityRepository).save(org.mockito.ArgumentMatchers.argThat(
                a -> a.getKind() == GarageActivity.Kind.COMPLETED && a.getGarageId() == null));
    }

    private static Message msg(String body) {
        MessageProperties p = new MessageProperties();
        p.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        return new Message(body.getBytes(StandardCharsets.UTF_8), p);
    }
}
