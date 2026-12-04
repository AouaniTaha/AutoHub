package tn.esprit.autoloc.listings.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import tn.esprit.autoloc.listings.enums.StatutReservation;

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

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "annonce_id")
    private Annonce annonce;
}
