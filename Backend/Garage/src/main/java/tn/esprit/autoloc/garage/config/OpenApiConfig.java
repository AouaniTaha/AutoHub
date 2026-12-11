package tn.esprit.autoloc.garage.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI garageOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("AutoHub Garage")
                .version("1.0.0")
                .description("Garages, services, horaires et mecaniciens"));
    }
}
