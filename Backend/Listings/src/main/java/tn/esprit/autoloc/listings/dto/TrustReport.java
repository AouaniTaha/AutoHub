package tn.esprit.autoloc.listings.dto;

import java.math.BigDecimal;
import java.util.List;

/** S4 : fiabilite d'une annonce / de son vendeur. */
public record TrustReport(
        Long annonceId,
        String sellerId,
        int score,                       // 0..100
        Badge badge,
        BigDecimal prixMedianComparable, // null si moins de 3 annonces comparables
        PrixPosition prixPosition,       // null si pas de comparaison possible
        List<String> raisons,
        boolean degrade,                 // vrai si un microservice distant n'a pas repondu
        List<String> sourcesIndisponibles) {

    public enum Badge { FIABLE, STANDARD, A_SURVEILLER }

    public enum PrixPosition { SOUS_LE_MARCHE, DANS_LA_MOYENNE, AU_DESSUS }
}
