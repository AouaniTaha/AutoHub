package tn.esprit.autoloc.listings.dto;

import java.math.BigDecimal;
import java.util.List;

/** S3 : verdict ligne par ligne + total des lignes achetables. */
public record CartCheckResponse(
        String buyerId,
        String vehicleId,
        String vehicule,                 // "Renault Clio 2018" (pour l'affichage)
        List<LineVerdict> lignes,
        BigDecimal total,                // somme des lignes achetables (OK ou AVERTISSEMENT)
        boolean commandePossible,        // vrai si aucune ligne bloquante
        List<String> avertissements) {

    public enum Verdict {
        OK(true),
        AVERTISSEMENT(true),            // achetable, mais a signaler a l'acheteur
        INTROUVABLE(false),
        INDISPONIBLE(false),            // annonce masquee (rupture)
        AUTO_ACHAT(false),              // l'acheteur est le vendeur
        INCOMPATIBLE(false),            // ne va pas sur ce vehicule
        STOCK_INSUFFISANT(false),
        DOUBLON_CATEGORIE(false);       // deux pieces de la meme categorie dans le panier

        private final boolean achetable;

        Verdict(boolean achetable) {
            this.achetable = achetable;
        }

        public boolean isAchetable() {
            return achetable;
        }
    }

    public record LineVerdict(Long annonceId, String titre, int quantite, BigDecimal prixUnitaire,
                              BigDecimal sousTotal, Verdict verdict, String message) {
    }
}
