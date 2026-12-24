package tn.esprit.autoloc.listings.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Entity
@Table(name = "compatibilite")
@Getter @Setter @NoArgsConstructor
public class Compatibilite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String marque;

    @NotBlank
    private String modele;

    @Min(1950)
    private int anneeDebut;

    @Min(1950)
    private int anneeFin;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "annonce_id")
    private Annonce annonce;

    @JsonIgnore
    @AssertTrue(message = "anneeFin doit etre superieure ou egale a anneeDebut")
    public boolean isPlageValide() {
        return anneeFin >= anneeDebut;
    }
}
