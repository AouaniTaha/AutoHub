package tn.esprit.autoloc.listings.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A3 : un acheteur demande a etre prevenu quand une annonce en rupture est de nouveau disponible. */
@Entity
@Table(name = "stock_alert", uniqueConstraints = @UniqueConstraint(columnNames = {"annonce_id", "buyer_id"}))
@Getter @Setter @NoArgsConstructor
public class StockAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "annonce_id", nullable = false)
    private Long annonceId;

    @Column(name = "buyer_id", nullable = false)
    private String buyerId;

    private Instant createdAt = Instant.now();
}
