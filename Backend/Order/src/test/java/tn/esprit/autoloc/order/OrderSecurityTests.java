package tn.esprit.autoloc.order;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.autoloc.order.security.KeycloakRoleConverter;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
class OrderSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KeycloakRoleConverter roleConverter;

    @Autowired
    @Qualifier("taskExecutor")
    private Executor taskExecutor;

    @Autowired
    private MessagePostProcessor jwtPropagationBeforePublishPostProcessor;

    @Test
    void keycloakRoleConverter_convertsRealmAndClientRolesToSpringRoles() {
        Jwt jwtToken = Jwt.withTokenValue("mock-token")
                .header("alg", "RS256")
                .claim("iss", "http://localhost:8080/realms/autohub")
                .claim("preferred_username", "admin")
                .claim("realm_access", Map.of("roles", List.of("admin", "buyer")))
                .claim("resource_access", Map.of("autohub-order-client", Map.of("roles", List.of("seller"))))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        Collection<GrantedAuthority> authorities = roleConverter.convert(jwtToken);

        assertThat(authorities)
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_BUYER", "ROLE_SELLER");
    }

    @Test
    void unauthenticatedRequest_returns401() throws Exception {
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void buyerCannotAccessAdminEndpoints_returns403() throws Exception {
        mockMvc.perform(get("/api/orders/async-audit")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_BUYER"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/orders/9999")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_BUYER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessOrdersAndAudit_returns200() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/orders/async-audit")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void asyncExecutor_propagatesSecurityContextAndJwtToken() throws Exception {
        Jwt mockJwt = Jwt.withTokenValue("propagated-jwt-token")
                .header("alg", "RS256")
                .claim("preferred_username", "buyer")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        JwtAuthenticationToken auth = new JwtAuthenticationToken(
                mockJwt, List.of(new SimpleGrantedAuthority("ROLE_BUYER")), "buyer");
        SecurityContextHolder.getContext().setAuthentication(auth);

        try {
            String tokenInAsyncThread = CompletableFuture.supplyAsync(() -> {
                Authentication asyncAuth = SecurityContextHolder.getContext().getAuthentication();
                if (asyncAuth instanceof JwtAuthenticationToken jwtAuth) {
                    return jwtAuth.getToken().getTokenValue();
                }
                return null;
            }, taskExecutor).get();

            assertThat(tokenInAsyncThread).isEqualTo("propagated-jwt-token");

            // Verification de la propagation dans les headers RabbitMQ
            Message message = new Message("{}".getBytes(), new MessageProperties());
            Message processed = jwtPropagationBeforePublishPostProcessor.postProcessMessage(message);
            String authHeader = processed.getMessageProperties().getHeader("Authorization");
            assertThat(authHeader).isEqualTo("Bearer propagated-jwt-token");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
