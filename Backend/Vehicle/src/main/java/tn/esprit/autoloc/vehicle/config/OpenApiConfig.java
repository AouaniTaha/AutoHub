package tn.esprit.autoloc.vehicle.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AutoHub Vehicle Service API")
                        .version("1.0.0")
                        .description("Vehicle microservice API with full CRUD operations for Brands, Models, and Vehicles"));
    }
}
