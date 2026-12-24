package tn.esprit.autoloc.payment.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.payment.config.RabbitConfiguration;
import tn.esprit.autoloc.payment.service.PaymentService;
import tn.esprit.autoloc.payment.service.PaymentService.OrderCancelledEvent;

@Component
public class OrderEventListener {
    private final PaymentService payments;

    public OrderEventListener(PaymentService payments) {
        this.payments = payments;
    }

    @RabbitListener(queues = RabbitConfiguration.ORDER_CANCELLED_QUEUE)
    public void onOrderCancelled(OrderCancelledEvent event) {
        payments.handleOrderCancelled(event);
    }
}
