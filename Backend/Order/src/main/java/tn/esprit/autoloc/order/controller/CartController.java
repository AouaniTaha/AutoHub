package tn.esprit.autoloc.order.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.order.domain.entity.Cart;
import tn.esprit.autoloc.order.dto.CartItemRequest;
import tn.esprit.autoloc.order.dto.ValidatedCartResponse;
import tn.esprit.autoloc.order.service.CartService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/carts")
@Tag(name = "4. Carts - CRUD & Stock Validation")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @Operation(summary = "List all carts")
    @GetMapping
    public ResponseEntity<List<Cart>> getAllCarts() {
        return ResponseEntity.ok(cartService.getAllCarts());
    }

    @Operation(summary = "Get or create a buyer's cart")
    @GetMapping("/buyer/{buyerId}")
    public ResponseEntity<Cart> getOrCreateCart(@PathVariable UUID buyerId) {
        return ResponseEntity.ok(cartService.getOrCreateCartByBuyerId(buyerId));
    }

    @Operation(summary = "Add an item to a buyer's cart (local)")
    @PostMapping("/buyer/{buyerId}/items")
    public ResponseEntity<Cart> addItem(@PathVariable UUID buyerId,
                                        @Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cartService.addItemToCart(buyerId, request));
    }

    @Operation(summary = "[Sync 1-MS: LISTINGS] Add an item with live stock validation via OpenFeign")
    @PostMapping("/buyer/{buyerId}/items/validated")
    public ResponseEntity<ValidatedCartResponse> addValidatedItem(@PathVariable UUID buyerId,
                                                                  @Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartService.addValidatedItemToCart(buyerId, request));
    }

    @Operation(summary = "Update a cart item's quantity")
    @PutMapping("/buyer/{buyerId}/items/{itemId}")
    public ResponseEntity<Cart> updateItemQuantity(@PathVariable UUID buyerId,
                                                   @PathVariable Long itemId,
                                                   @RequestParam int quantity) {
        return ResponseEntity.ok(cartService.updateCartItemQuantity(buyerId, itemId, quantity));
    }

    @Operation(summary = "Remove an item from a buyer's cart")
    @DeleteMapping("/buyer/{buyerId}/items/{itemId}")
    public ResponseEntity<Cart> removeItem(@PathVariable UUID buyerId,
                                           @PathVariable Long itemId) {
        return ResponseEntity.ok(cartService.removeItemFromCart(buyerId, itemId));
    }
}
