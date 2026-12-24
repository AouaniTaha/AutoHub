package tn.esprit.autoloc.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutOrderRequest {

    @NotNull(message = "buyerId est obligatoire")
    private UUID buyerId;

    @NotBlank(message = "paymentMethod est obligatoire (ex: CARD, WALLET, BANK_TRANSFER)")
    private String paymentMethod;

    /**
     * Si vrai, les articles sont recuperes depuis le panier de l'acheteur puis le panier est vide apres paiement.
     * Sinon, la liste `items` ci-dessous est utilisee.
     */
    @Builder.Default
    private boolean fromCart = false;

    private List<CartItemRequest> items;
}
