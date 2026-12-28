package org.example.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
public class DocsRoutesConfig {

    @Value("${gateway.public-url:http://localhost:8090}")
    private String gatewayUrl;
    private final ObjectMapper mapper = new ObjectMapper();

    @Bean
    public RouteLocator docsRoutes(RouteLocatorBuilder builder) {
        Map<String, String> services = new LinkedHashMap<>();
        services.put("listings", "listings");
        services.put("payments", "PAYMENT");
        services.put("vehicles", "vehicles");
        services.put("appointments", "APPOINTMENT");
        services.put("orders", "ORDER");
        services.put("garages", "GARAGE");
        services.put("users", "user");

        RouteLocatorBuilder.Builder routes = builder.routes();
        services.forEach((path, lbName) -> routes.route(path + "-docs", r -> r
                .path("/" + path + "/v3/api-docs")
                .filters(f -> f.stripPrefix(1)
                        .modifyResponseBody(String.class, String.class, (exchange, body) -> {
                            try {
                                ObjectNode root = (ObjectNode) mapper.readTree(body);
                                root.putArray("servers").addObject().put("url", gatewayUrl);
                                return Mono.just(mapper.writeValueAsString(root));
                            } catch (Exception e) {
                                return Mono.just(body);
                            }
                        }))
                .uri("lb://" + lbName)));
        return routes.build();
    }
}