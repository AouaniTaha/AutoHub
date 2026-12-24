package tn.esprit.autoloc.order.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${app.gateway.url:http://100.67.163.37:8090}")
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

        return new OpenAPI()
                .info(new Info()
                        .title("AutoHub Order Microservice API")
                        .version("1.0.0")
                        .description("API de gestion des paniers, commandes, Saga Checkout et evenements asynchrones"))
                .servers(List.of(gatewayServer, localServer));
    }
}
