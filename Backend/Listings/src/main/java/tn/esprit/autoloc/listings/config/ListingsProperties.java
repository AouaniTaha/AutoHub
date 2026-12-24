package tn.esprit.autoloc.listings.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** Parametres metier et RabbitMQ (prefixe "listings" dans application.properties). */
@ConfigurationProperties(prefix = "listings")
public record ListingsProperties(
        @DefaultValue SellerRules seller,
        @DefaultValue StockRules stock,
        @DefaultValue ReservationRules reservation,
        @DefaultValue CartRules cart,
        @DefaultValue RabbitSettings rabbit) {

    /** S1 : nombre max d'annonces actives selon le profil du vendeur. */
    public record SellerRules(@DefaultValue("5") int quotaUnverified,
                              @DefaultValue("50") int quotaVerified,
                              @DefaultValue("500") int quotaPro) {
    }

    /** A3 : seuil de stock bas. */
    public record StockRules(@DefaultValue("3") int lowThreshold) {
    }

    /** A2 : duree de vie d'une reservation RESERVED non payee. */
    public record ReservationRules(@DefaultValue("30m") Duration ttl,
                                   @DefaultValue("100") int batchSize) {
    }

    /** S3 : fenetre de detection des commandes recentes. */
    public record CartRules(@DefaultValue("30") int recentOrderDays) {
    }

    public record RabbitSettings(@DefaultValue("autohub.order.exchange") String exchange,
                                 @DefaultValue("listings.dlx") String deadLetterExchange,
                                 @DefaultValue("listings.order-paid") String orderPaidQueue,
                                 @DefaultValue("order.paid") String orderPaidKey,
                                 @DefaultValue("listings.order-cancelled") String orderCancelledQueue,
                                 @DefaultValue("order.cancelled") String orderCancelledKey) {
    }
}
