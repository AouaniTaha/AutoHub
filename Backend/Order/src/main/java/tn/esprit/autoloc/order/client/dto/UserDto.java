package tn.esprit.autoloc.order.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Aligne avec UserDto du microservice USER :
 * id, uuid, firstName, lastName, email, phone, address, active, suspended, sellerRating, totalSales
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserDto {

    private Long userId;

    @JsonAlias("id")
    private Object rawId;

    private UUID uuid;

    @JsonAlias("prenom")
    private String firstName;

    @JsonAlias("nom")
    private String lastName;

    private String email;

    @JsonAlias("telephone")
    private String phone;

    private String address;

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private boolean suspended = false;

    private Double sellerRating;

    private Integer totalSales;
}
