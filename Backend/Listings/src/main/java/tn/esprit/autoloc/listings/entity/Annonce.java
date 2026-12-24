package tn.esprit.autoloc.listings.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;
import tn.esprit.autoloc.listings.enums.Etat;
import tn.esprit.autoloc.listings.enums.TypePiece;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "annonce", indexes = {
        @Index(name = "idx_annonce_categorie", columnList = "categorie"),
        @Index(name = "idx_annonce_etat", columnList = "etat"),
        @Index(name = "idx_annonce_prix", columnList = "prix"),
        @Index(name = "idx_annonce_ville", columnList = "ville")
})
@Getter @Setter @NoArgsConstructor
public class Annonce {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String sellerId;

    @NotBlank
    private String titre;

    @NotBlank
    private String categorie;

    @Enumerated(EnumType.STRING)
    @NotNull
    private Etat etat;

    @Enumerated(EnumType.STRING)
    @NotNull
    private TypePiece type;

    @NotNull
    @Positive
    @Column(precision = 12, scale = 2)
    private BigDecimal prix;

    @Min(0)
    private int stock;

    @Min(0)
    private int stockReserve;

    private String ville;

    // false = masquee des recherches (rupture de stock). Pilotee par le stock, voir StockAlertService
    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean visible = true;

    @Valid
    @OneToMany(mappedBy = "annonce", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Compatibilite> compatibilites = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "annonce", cascade = CascadeType.ALL)
    private List<Reservation> reservations = new ArrayList<>();
}
