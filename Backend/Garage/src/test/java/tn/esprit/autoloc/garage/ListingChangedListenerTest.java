package tn.esprit.autoloc.garage;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.autoloc.garage.domain.Prepayment;
import tn.esprit.autoloc.garage.messaging.ListingChangedListener;
import tn.esprit.autoloc.garage.messaging.ProcessedEventRepository;
import tn.esprit.autoloc.garage.repository.PrepaymentRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ListingChangedListenerTest {

    private PrepaymentRepository prepaymentRepository;
    private ProcessedEventRepository processedRepository;
    private ListingChangedListener listener;
    private Prepayment prepayment;

    @BeforeEach
    void setUp() {
        prepaymentRepository = mock(PrepaymentRepository.class);
        processedRepository = mock(ProcessedEventRepository.class);
        listener = new ListingChangedListener(prepaymentRepository, processedRepository,
                new ObjectMapper().findAndRegisterModules());

        prepayment = new Prepayment();
        prepayment.setGarageId(UUID.randomUUID());
        prepayment.setServiceId(UUID.randomUUID());
        prepayment.setVehicleId(1L);
        prepayment.setListingId(2L);
        prepayment.setBuyerId(UUID.randomUUID());
        prepayment.setAmount(new BigDecimal("80.00"));
        prepayment.setMethod("CARD");
        prepayment.setStatus(Prepayment.Status.SUCCEEDED);

        when(prepaymentRepository.findAll()).thenReturn(List.of(prepayment));
        when(prepaymentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void withdrawnListingRefundsLinkedPrepayment() throws Exception {
        listener.onMessage(msg("{\"listingId\":2,\"titre\":\"Plaquettes\",\"availableStock\":0,\"active\":false}"));

        assertThat(prepayment.getStatus()).isEqualTo(Prepayment.Status.REFUNDED);
        assertThat(prepayment.getFailureReason()).contains("retirée");
        verify(prepaymentRepository).save(prepayment);
    }

    @Test
    void zeroStockRefundsEvenWhenStillActive() throws Exception {
        listener.onMessage(msg("{\"listingId\":2,\"availableStock\":0,\"active\":true}"));

        assertThat(prepayment.getStatus()).isEqualTo(Prepayment.Status.REFUNDED);
    }

    @Test
    void healthyListingLeavesPrepaymentUntouched() throws Exception {
        listener.onMessage(msg("{\"listingId\":2,\"availableStock\":5,\"active\":true}"));

        assertThat(prepayment.getStatus()).isEqualTo(Prepayment.Status.SUCCEEDED);
        verify(prepaymentRepository, never()).save(any());
    }

    @Test
    void otherListingDoesNotAffectThisPrepayment() throws Exception {
        listener.onMessage(msg("{\"listingId\":999,\"availableStock\":0,\"active\":false}"));

        assertThat(prepayment.getStatus()).isEqualTo(Prepayment.Status.SUCCEEDED);
        verify(prepaymentRepository, never()).save(any());
    }

    @Test
    void envelopePayloadIsUnwrapped() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(processedRepository.existsById(eventId)).thenReturn(false);
        listener.onMessage(msg("{\"eventId\":\"" + eventId + "\",\"type\":\"LISTING_CHANGED\","
                + "\"payload\":{\"listingId\":2,\"availableStock\":0,\"active\":false}}"));

        assertThat(prepayment.getStatus()).isEqualTo(Prepayment.Status.REFUNDED);
        verify(processedRepository).save(any());
    }

    @Test
    void duplicateEventIsIgnored() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(processedRepository.existsById(eventId)).thenReturn(true);
        listener.onMessage(msg("{\"eventId\":\"" + eventId + "\",\"payload\":{\"listingId\":2,\"active\":false}}"));

        assertThat(prepayment.getStatus()).isEqualTo(Prepayment.Status.SUCCEEDED);
        verify(prepaymentRepository, never()).save(any());
    }

    @Test
    void eventWithoutListingIdIsRejectedSoItDeadLetters() {
        assertThatThrownBy(() -> listener.onMessage(msg("{\"availableStock\":3}")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(prepaymentRepository, never()).save(any());
    }

    private static Message msg(String body) {
        MessageProperties p = new MessageProperties();
        p.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        return new Message(body.getBytes(StandardCharsets.UTF_8), p);
    }
}
