package tn.esprit.autoloc.order.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ListingDto {
    private Long id;
    private String sellerId;
    private String titre;
    private String categorie;
    private String etat;
    private String type;
    private BigDecimal prix;
    private int stock;
    private int stockReserve;
    private String ville;
    @Builder.Default
    private boolean visible = true;

    public int getAvailableStock() {
        return Math.max(0, stock - stockReserve);
    }

    public UUID getSellerIdAsUuid() {
        if (sellerId == null || sellerId.isBlank()) {
            return UUID.nameUUIDFromBytes("default-seller".getBytes(StandardCharsets.UTF_8));
        }
        try {
            return UUID.fromString(sellerId);
        } catch (IllegalArgumentException ex) {
            return UUID.nameUUIDFromBytes(sellerId.getBytes(StandardCharsets.UTF_8));
        }
    }
}
