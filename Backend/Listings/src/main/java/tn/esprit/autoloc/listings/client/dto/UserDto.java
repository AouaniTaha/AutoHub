package tn.esprit.autoloc.listings.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

/**
 * Reponse du microservice User.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserDto(
        String id,
        @JsonAlias({"nom", "name"}) String username,
        String role,
        String status,
        Boolean verified,
        @JsonAlias("createdAt") LocalDateTime memberSince) {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String ROLE_SELLER = "SELLER";
    private static final String ROLE_PRO_SELLER = "PRO_SELLER";

    @JsonIgnore
    public boolean isActive() {
        return STATUS_ACTIVE.equalsIgnoreCase(status);
    }

    @JsonIgnore
    public boolean isPro() {
        return ROLE_PRO_SELLER.equalsIgnoreCase(role) || "ROLE_PRO_SELLER".equalsIgnoreCase(role);
    }

    @JsonIgnore
    public boolean isSeller() {
        return ROLE_SELLER.equalsIgnoreCase(role) || "ROLE_SELLER".equalsIgnoreCase(role) || isPro();
    }

    @JsonIgnore
    public boolean isVerified() {
        return Boolean.TRUE.equals(verified);
    }
}
