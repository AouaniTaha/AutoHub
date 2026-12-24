package tn.esprit.autoloc.listings.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import tn.esprit.autoloc.listings.enums.StatutReservation;

import java.time.Instant;

@Entity
@Table(name = "reservation")
@Getter @Setter @NoArgsConstructor
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // unique : garantit l'idempotence (une reservation par commande)
    @Column(unique = true, nullable = false)
    private String orderId;

    private int quantite;

    @Enumerated(EnumType.STRING)
    private StatutReservation statut = StatutReservation.RESERVED;

    // A2 : sert a detecter les reservations non payees a expirer.
    // Null pour les reservations creees avant cette version (elles n'expirent jamais automatiquement).
    @Column(updatable = false)
    private Instant createdAt;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "annonce_id")
    private Annonce annonce;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
