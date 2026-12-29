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

    private final String gatewayPublicUrl;
    private final ObjectMapper mapper = new ObjectMapper();

    public DocsRoutesConfig(@Value("${app.gateway.public-url:/}") String gatewayPublicUrl) {
        this.gatewayPublicUrl = gatewayPublicUrl;
    }

    @Bean
    public RouteLocator docsRoutes(RouteLocatorBuilder builder) {
        Map<String, String> springServices = new LinkedHashMap<>();
        springServices.put("listings", "listings");
        springServices.put("payments", "payment");
        springServices.put("vehicles", "vehicles");
        springServices.put("appointments", "appointment");
        springServices.put("orders", "order");
        springServices.put("garages", "garage");

        RouteLocatorBuilder.Builder routes = builder.routes();
        springServices.forEach((path, lbName) -> routes.route(path + "-docs", r -> r
                .path("/" + path + "/v3/api-docs")
                .filters(f -> f.stripPrefix(1)
                        .modifyResponseBody(String.class, String.class, (exchange, body) -> rewriteServers(body)))
                .uri("lb://" + lbName)));

        // .NET shared service (UserNet) OpenAPI JSON
        routes.route("usernet-docs", r -> r
                .path("/usernet/swagger/v1/swagger.json")
                .filters(f -> f.stripPrefix(1)
                        .modifyResponseBody(String.class, String.class, (exchange, body) -> rewriteServers(body)))
                .uri("lb://usernet"));

        return routes.build();
    }

    private Mono<String> rewriteServers(String body) {
        if (body == null || body.isBlank()) {
            return Mono.justOrEmpty(body);
        }
        try {
            ObjectNode root = (ObjectNode) mapper.readTree(body);
            root.putArray("servers").addObject().put("url", gatewayPublicUrl);
            return Mono.just(mapper.writeValueAsString(root));
        } catch (Exception e) {
            return Mono.just(body);
        }
    }
}
