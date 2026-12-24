package tn.esprit.autoloc.garage.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Keycloak OIDC resource server for Garage.
 *
 * <p>Roles from Keycloak live in {@code realm_access.roles}; they are mapped to
 * Spring authorities with a {@code ROLE_} prefix so {@code hasRole("ADMIN")}
 * matches the Keycloak ADMIN role.
 */
@Configuration
@EnableWebSecurity
@ConditionalOnProperty(name = "garage.security.enabled", havingValue = "true", matchIfMissing = true)
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**", "/v3/api-docs/**",
                                "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/garages/**").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/garages/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthConverter())));
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${garage.keycloak.issuer-uri:http://localhost:8080/realms/autohub}") String issuerUri) {
        return JwtDecoders.fromIssuerLocation(issuerUri);
    }

    private JwtAuthenticationConverter jwtAuthConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        JwtGrantedAuthoritiesConverter defaults = new JwtGrantedAuthoritiesConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<?> roles = null;
            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> c) {
                roles = c;
            }
            if (roles == null) {
                return defaults.convert(jwt);
            }
            List<String> authorities = roles.stream()
                    .map(Object::toString)
                    .map(r -> "ROLE_" + r)
                    .collect(Collectors.toList());
            return authorities.stream()
                    .map(a -> new org.springframework.security.core.authority.SimpleGrantedAuthority(a))
                    .collect(Collectors.toList());
        });
        return converter;
    }
}
