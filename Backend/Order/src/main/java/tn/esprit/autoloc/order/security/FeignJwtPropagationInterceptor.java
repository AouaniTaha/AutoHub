package tn.esprit.autoloc.order.security;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Intercepteur OpenFeign qui propage automatiquement le jeton Bearer JWT
 * du SecurityContext courant vers les microservices appeles (USER, LISTINGS, PAYMENT),
 * y compris depuis un thread asynchrone gere par DelegatingSecurityContextAsyncTaskExecutor.
 */
@Component
public class FeignJwtPropagationInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            String tokenValue = jwtAuth.getToken().getTokenValue();
            template.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenValue);
        }
    }
}
