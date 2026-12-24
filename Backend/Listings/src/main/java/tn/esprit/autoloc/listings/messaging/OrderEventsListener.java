package tn.esprit.autoloc.listings.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.listings.events.OrderCancelledEvent;
import tn.esprit.autoloc.listings.events.OrderPaidEvent;
import tn.esprit.autoloc.listings.service.ReservationService;

/**
 * A1 : le cycle de vie de la reservation suit les evenements de la commande.
 *
 * Les traitements sont idempotents (un message rejoue ne change rien). En cas d'erreur,
 * Spring retente 3 fois (application.properties) puis le message part en dead-letter queue.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventsListener {

    private final ReservationService reservations;

    @RabbitListener(queues = "${listings.rabbit.order-paid-queue}")
    public void onOrderPaid(OrderPaidEvent event) {
        log.info("OrderPaid recu : commande {}", event.orderId());
        reservations.confirmByOrderId(event.orderId());
    }

    @RabbitListener(queues = "${listings.rabbit.order-cancelled-queue}")
    public void onOrderCancelled(OrderCancelledEvent event) {
        log.info("OrderCancelled recu : commande {}", event.orderId());
        reservations.releaseByOrderId(event.orderId());
    }
}
