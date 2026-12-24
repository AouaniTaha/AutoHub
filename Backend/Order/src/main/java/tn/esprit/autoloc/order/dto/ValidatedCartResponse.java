package tn.esprit.autoloc.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.autoloc.order.domain.entity.Cart;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValidatedCartResponse {
    private Cart cart;
    private Long listingId;
    private String listingTitle;
    private BigDecimal unitPrice;
    private int addedQuantity;
    private int totalQuantityInCart;
    private int remainingAvailableStock;
    private BigDecimal estimatedLineSubtotal;
}
