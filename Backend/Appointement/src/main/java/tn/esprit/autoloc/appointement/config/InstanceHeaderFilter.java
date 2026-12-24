package tn.esprit.autoloc.appointement.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Ajoute l'en-tête X-Appointment-Instance sur chaque réponse HTTP afin de prouver
 * visuellement le load balancing lorsque plusieurs instances sont démarrées.
 */
@Component
public class InstanceHeaderFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Appointment-Instance";

    private final String instancePort;

    public InstanceHeaderFilter(@Value("${server.port:8084}") String instancePort) {
        this.instancePort = instancePort;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.setHeader(HEADER_NAME, instancePort);
        filterChain.doFilter(request, response);
    }
}
