package tn.esprit.autoloc.appointement.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuration OpenAPI / Swagger pour le portail centralisé (Gateway) et l'accès direct.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI appointmentOpenAPI(
            @Value("${autohub.openapi.server-url:}") String serverUrl) {
        final String securitySchemeName = "bearerAuth";
        OpenAPI api = new OpenAPI()
                .info(new Info()
                        .title("AutoHub — Appointment Service API")
                        .version("1.0.0")
                        .description("Gestion des rendez-vous garage : réservation, reprogrammation intelligente, "
                                + "alternatives, recommandations d'entretien et publication asynchrone via Outbox/RabbitMQ.")
                        .contact(new Contact().name("Oussema Trabelsi — AutoHub")))
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName, new SecurityScheme()
                                .name(securitySchemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));

        if (serverUrl != null && !serverUrl.isBlank()) {
            api.setServers(List.of(new Server().url(serverUrl).description("AutoHub API")));
        }
        return api;
    }
}
