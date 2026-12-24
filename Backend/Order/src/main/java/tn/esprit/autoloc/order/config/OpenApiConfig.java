package tn.esprit.autoloc.order.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${app.gateway.url:http://localhost:8090}")
    private String gatewayUrl;

    @Value("${server.port:8086}")
    private String serverPort;

    @Bean
    public OpenAPI orderOpenAPI() {
        Server gatewayServer = new Server()
                .url(gatewayUrl)
                .description("AutoHub API Gateway (Dali)");

        Server localServer = new Server()
                .url("http://localhost:" + serverPort)
                .description("Local Order Service");

        final String securitySchemeName = "bearerAuth";

        return new OpenAPI()
                .info(new Info()
                        .title("AutoHub Order Microservice API")
                        .version("1.0.0")
                        .description("API de gestion des paniers, commandes, Saga Checkout et evenements asynchrones (Securisee par Keycloak JWT)"))
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName, new SecurityScheme()
                                .name(securitySchemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Coller le jeton access_token obtenu depuis Keycloak (realm: autohub)")))
                .servers(List.of(gatewayServer, localServer));
    }
}
