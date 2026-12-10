package tn.esprit.autoloc.order.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.order.client.ListingsClient;
import tn.esprit.autoloc.order.client.dto.ListingDto;
import tn.esprit.autoloc.order.dto.CartItemRequest;
import tn.esprit.autoloc.order.dto.ValidatedCartResponse;
import tn.esprit.autoloc.order.domain.entity.Cart;
import tn.esprit.autoloc.order.domain.entity.CartItem;
import tn.esprit.autoloc.order.exception.BusinessRuleException;
import tn.esprit.autoloc.order.exception.ExternalServiceException;
import tn.esprit.autoloc.order.exception.ResourceNotFoundException;
import tn.esprit.autoloc.order.repository.CartRepository;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final ListingsClient listingsClient;

    @Transactional(readOnly = true)
    public List<Cart> getAllCarts() {
        return cartRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Cart getCartById(Long id) {
        return cartRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Panier introuvable avec l'id : " + id));
    }

    public Cart getOrCreateCartByBuyerId(UUID buyerId) {
        return cartRepository.findByBuyerId(buyerId)
                .orElseGet(() -> cartRepository.save(Cart.builder().buyerId(buyerId).build()));
    }

    public Cart addItemToCart(UUID buyerId, CartItemRequest request) {
        Cart cart = getOrCreateCartByBuyerId(buyerId);

        Optional<CartItem> existing = cart.getItems().stream()
                .filter(i -> i.getListingId().equals(request.getListingId()))
                .findFirst();

        if (existing.isPresent()) {
            CartItem item = existing.get();
            item.setQuantity(item.getQuantity() + request.getQuantity());
        } else {
            CartItem newItem = CartItem.builder()
                    .listingId(request.getListingId())
                    .quantity(request.getQuantity())
                    .build();
            cart.addItem(newItem);
        }

        return cartRepository.save(cart);
    }

    public Cart updateCartItemQuantity(UUID buyerId, Long itemId, int quantity) {
        Cart cart = cartRepository.findByBuyerId(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("Panier introuvable pour l'acheteur : " + buyerId));

        CartItem item = cart.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Article introuvable dans le panier avec l'id : " + itemId));

        item.setQuantity(quantity);
        return cartRepository.save(cart);
    }

    public Cart removeItemFromCart(UUID buyerId, Long itemId) {
        Cart cart = cartRepository.findByBuyerId(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("Panier introuvable pour l'acheteur : " + buyerId));

        CartItem item = cart.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Article introuvable dans le panier avec l'id : " + itemId));

        cart.removeItem(item);
        return cartRepository.save(cart);
    }

    public void deleteCart(Long id) {
        Cart cart = getCartById(id);
        cartRepository.delete(cart);
    }

    /**
     * SYNC-1 (Order -> LISTINGS):
     * Verifie l'existence et le stock disponible d'une annonce aupres du microservice LISTINGS
     * avant d'ajouter ou incrementer l'article dans le panier de l'acheteur.
     */
    public ValidatedCartResponse addValidatedItemToCart(UUID buyerId, CartItemRequest request) {
        ListingDto listing;
        try {
            listing = listingsClient.getListingById(request.getListingId());
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Annonce introuvable dans LISTINGS avec l'id : " + request.getListingId());
        } catch (FeignException ex) {
            throw new ExternalServiceException("Microservice LISTINGS indisponible : " + ex.getMessage(), ex);
        }

        if (listing == null) {
            throw new ResourceNotFoundException("Annonce introuvable dans LISTINGS avec l'id : " + request.getListingId());
        }

        Cart cart = getOrCreateCartByBuyerId(buyerId);
        int existingQty = cart.getItems().stream()
                .filter(i -> i.getListingId().equals(request.getListingId()))
                .mapToInt(CartItem::getQuantity)
                .sum();

        int desiredTotalQty = existingQty + request.getQuantity();
        int availableStock = listing.getAvailableStock();

        if (desiredTotalQty > availableStock) {
            throw new BusinessRuleException(
                    "Stock insuffisant pour l'annonce " + request.getListingId()
                            + " ('" + listing.getTitre() + "') : demande=" + desiredTotalQty
                            + ", disponible=" + availableStock
            );
        }

        Cart savedCart = addItemToCart(buyerId, request);
        BigDecimal unitPrice = listing.getPrix() != null ? listing.getPrix() : BigDecimal.ZERO;

        return ValidatedCartResponse.builder()
                .cart(savedCart)
                .listingId(listing.getId())
                .listingTitle(listing.getTitre())
                .unitPrice(unitPrice)
                .addedQuantity(request.getQuantity())
                .totalQuantityInCart(desiredTotalQty)
                .remainingAvailableStock(availableStock - desiredTotalQty)
                .estimatedLineSubtotal(unitPrice.multiply(BigDecimal.valueOf(desiredTotalQty)))
                .build();
    }

    public void clearCartByBuyerId(UUID buyerId) {
        cartRepository.findByBuyerId(buyerId).ifPresent(cart -> {
            cart.getItems().clear();
            cartRepository.save(cart);
        });
    }

    /**
     * ASYNC-3 helper: synchronise tous les paniers affectes lorsqu'une annonce devient indisponible
     * ou voit son stock disponible diminuer.
     */
    public int syncCartsOnListingChange(Long listingId, int availableStock, boolean active) {
        List<Cart> allCarts = cartRepository.findAll();
        int affectedCarts = 0;

        for (Cart cart : allCarts) {
            boolean modified = false;
            Iterator<CartItem> iterator = cart.getItems().iterator();
            while (iterator.hasNext()) {
                CartItem item = iterator.next();
                if (item.getListingId().equals(listingId)) {
                    if (!active || availableStock <= 0) {
                        iterator.remove();
                        modified = true;
                    } else if (item.getQuantity() > availableStock) {
                        item.setQuantity(availableStock);
                        modified = true;
                    }
                }
            }
            if (modified) {
                cartRepository.save(cart);
                affectedCarts++;
            }
        }
        return affectedCarts;
    }
}
