package tn.esprit.autoloc.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.autoloc.order.client.dto.UserDto;
import tn.esprit.autoloc.order.domain.entity.Order;
import tn.esprit.autoloc.order.domain.enums.OrderStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BuyerOrderSummaryResponse {
    private UserDto buyer;
    private int totalOrders;
    private Map<OrderStatus, Long> ordersByStatus;
    private BigDecimal totalSpentExclCancelled;
    private BigDecimal averageOrderValue;
    private Long latestOrderId;
    private List<Order> orders;
}
