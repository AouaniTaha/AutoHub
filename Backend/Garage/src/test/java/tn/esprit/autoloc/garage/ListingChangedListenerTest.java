package tn.esprit.autoloc.garage;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.autoloc.garage.domain.PartsOrder;
import tn.esprit.autoloc.garage.messaging.ListingChangedListener;
import tn.esprit.autoloc.garage.messaging.ProcessedEventRepository;
import tn.esprit.autoloc.garage.repository.PartsOrderRepository;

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

    private PartsOrderRepository partsOrderRepository;
    private ProcessedEventRepository processedRepository;
    private ListingChangedListener listener;
    private PartsOrder order;

    @BeforeEach
    void setUp() {
        partsOrderRepository = mock(PartsOrderRepository.class);
        processedRepository = mock(ProcessedEventRepository.class);
        listener = new ListingChangedListener(partsOrderRepository, processedRepository,
                new ObjectMapper().findAndRegisterModules());

        order = new PartsOrder();
        order.setGarageId(UUID.randomUUID());
        order.setVehicleId(1L);
        order.setBuyerId(UUID.randomUUID());
        order.setListingId(2L);
        order.setTitleSnapshot("Plaquettes");
        order.setSellerId(UUID.randomUUID());
        order.setUnitPrice(new BigDecimal("80.00"));
        order.setQuantity(1);
        order.setTotalAmount(new BigDecimal("80.00"));
        order.setStatus(PartsOrder.Status.CREATED);

        when(partsOrderRepository.findByListingId(2L)).thenReturn(List.of(order));
        when(partsOrderRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void withdrawnListingCancelsLinkedOrder() throws Exception {
        listener.onMessage(msg("{\"listingId\":2,\"title\":\"Plaquettes\",\"availableStock\":0,\"active\":false}"));

        assertThat(order.getStatus()).isEqualTo(PartsOrder.Status.CANCELLED);
        assertThat(order.getFailureReason()).contains("retirée");
        verify(partsOrderRepository).save(order);
    }

    @Test
    void zeroStockCancelsEvenWhenStillActive() throws Exception {
        listener.onMessage(msg("{\"listingId\":2,\"availableStock\":0,\"active\":true}"));

        assertThat(order.getStatus()).isEqualTo(PartsOrder.Status.CANCELLED);
    }

    @Test
    void healthyListingLeavesOrderUntouched() throws Exception {
        listener.onMessage(msg("{\"listingId\":2,\"availableStock\":5,\"active\":true}"));

        assertThat(order.getStatus()).isEqualTo(PartsOrder.Status.CREATED);
        verify(partsOrderRepository, never()).save(any());
    }

    @Test
    void otherListingDoesNotAffectThisOrder() throws Exception {
        listener.onMessage(msg("{\"listingId\":999,\"availableStock\":0,\"active\":false}"));

        assertThat(order.getStatus()).isEqualTo(PartsOrder.Status.CREATED);
        verify(partsOrderRepository, never()).save(any());
    }

    @Test
    void envelopePayloadIsUnwrapped() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(processedRepository.existsById(eventId)).thenReturn(false);
        listener.onMessage(msg("{\"eventId\":\"" + eventId + "\",\"type\":\"LISTING_CHANGED\","
                + "\"payload\":{\"listingId\":2,\"availableStock\":0,\"active\":false}}"));

        assertThat(order.getStatus()).isEqualTo(PartsOrder.Status.CANCELLED);
        verify(processedRepository).save(any());
    }

    @Test
    void duplicateEventIsIgnored() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(processedRepository.existsById(eventId)).thenReturn(true);
        listener.onMessage(msg("{\"eventId\":\"" + eventId + "\",\"payload\":{\"listingId\":2,\"active\":false}}"));

        assertThat(order.getStatus()).isEqualTo(PartsOrder.Status.CREATED);
        verify(partsOrderRepository, never()).save(any());
    }

    @Test
    void eventWithoutListingIdIsRejected() {
        assertThatThrownBy(() -> listener.onMessage(msg("{\"availableStock\":3}")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(partsOrderRepository, never()).save(any());
    }

    private static Message msg(String body) {
        MessageProperties p = new MessageProperties();
        p.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        return new Message(body.getBytes(StandardCharsets.UTF_8), p);
    }
}
