package tn.esprit.autoloc.garage.client.dto;

import java.math.BigDecimal;
import java.util.List;

/** An item from LISTINGS GET /api/listings and /api/listings/compatible. */
public record ListingDto(
        Long id,
        String sellerId,
        String titre,
        String categorie,
        String etat,
        String type,
        BigDecimal prix,
        Integer stock,
        Integer stockReserve,
        String ville,
        Boolean visible,
        List<CompatibilityDto> compatibilites) {

    public record CompatibilityDto(Long id, String marque, String modele,
                                   Integer anneeDebut, Integer anneeFin) {
    }

    public int availableStock() {
        int reserved = stockReserve == null ? 0 : stockReserve;
        return (stock == null ? 0 : stock) - reserved;
    }

    /** True when one compatibility entry covers the given model year. */
    public boolean fits(String brand, String model, Integer year) {
        if (compatibilites == null || brand == null || model == null) {
            return false;
        }
        String wantedBrand = brand.trim().toLowerCase(java.util.Locale.ROOT);
        String wantedModel = model.trim().toLowerCase(java.util.Locale.ROOT);
        return compatibilites.stream().anyMatch(c ->
                c.marque() != null && c.modele() != null
                        && c.marque().trim().toLowerCase(java.util.Locale.ROOT).equals(wantedBrand)
                        && c.modele().trim().toLowerCase(java.util.Locale.ROOT).equals(wantedModel)
                        && (year == null
                            || ((c.anneeDebut() == null || year >= c.anneeDebut())
                                && (c.anneeFin() == null || year <= c.anneeFin()))));
    }
}
