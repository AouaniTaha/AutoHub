package tn.esprit.autoloc.order.security;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

/**
 * Utilitaire d'extraction du jeton Bearer JWT depuis le SecurityContext courant
 * pour sa propagation dans les messages asynchrones (RabbitMQ) ou appels externes.
 */
public final class JwtTokenExtractor {

    private JwtTokenExtractor() {
    }

    public static Optional<String> getCurrentBearerToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            return Optional.of("Bearer " + jwtAuth.getToken().getTokenValue());
        }
        return Optional.empty();
    }

    public static String authorizationHeaderName() {
        return HttpHeaders.AUTHORIZATION;
    }
}
