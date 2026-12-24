package tn.esprit.autoloc.order.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Convertit les roles Keycloak presents dans le JWT (realm_access.roles et
 * resource_access.<clientId>.roles) en GrantedAuthority Spring Security
 * prefixes par "ROLE_" (ex: ADMIN -> ROLE_ADMIN).
 */
@Component
public class KeycloakRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private final String clientId;

    public KeycloakRoleConverter(@Value("${app.security.keycloak.client-id:autohub-order-client}") String clientId) {
        this.clientId = clientId;
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();

        // 1. Extraction des Realm Roles (realm_access.roles)
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess != null) {
            extractRoles(realmAccess.get("roles"), authorities);
        }

        // 2. Extraction des Client Roles (resource_access.<clientId>.roles)
        Map<String, Object> resourceAccess = jwt.getClaimAsMap("resource_access");
        if (resourceAccess != null && resourceAccess.get(clientId) instanceof Map<?, ?> clientAccess) {
            extractRoles(clientAccess.get("roles"), authorities);
        }

        return authorities;
    }

    private void extractRoles(Object rolesClaim, Set<GrantedAuthority> authorities) {
        if (rolesClaim instanceof Collection<?> roles) {
            for (Object role : roles) {
                if (role != null) {
                    String roleName = role.toString().trim().toUpperCase(Locale.ROOT);
                    if (!roleName.isEmpty()) {
                        String springRole = roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName;
                        authorities.add(new SimpleGrantedAuthority(springRole));
                    }
                }
            }
        }
    }
}
