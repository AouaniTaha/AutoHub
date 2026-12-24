package tn.esprit.autoloc.user.integration;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class OrderClientFallbackFactory implements FallbackFactory<OrderClient> {

    @Override
    public OrderClient create(Throwable cause) {
        return new OrderClient() {
            @Override
            public List<RemoteOrderDto> getOrdersByBuyer(String buyerId) {
                // Return empty list when Order service is unavailable
                return Collections.emptyList();
            }
        };
    }
}
