package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class RouteDefinitionTest {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void everyServiceHasAnApiRouteAndADocsRoute() {
        Map<String, String> uris = routeLocator.getRoutes().collectList().block()
                .stream().collect(Collectors.toMap(Route::getId, r -> r.getUri().toString()));

        assertThat(uris).containsEntry("garage", "lb://GARAGE");
        assertThat(uris).containsEntry("payment", "lb://PAYMENT");
        assertThat(uris).containsEntry("user", "lb://USER");
        assertThat(uris).containsEntry("vehicle", "lb://VEHICLE");
        assertThat(uris).containsEntry("listings", "lb://LISTINGS");
        assertThat(uris).containsEntry("order", "lb://ORDER");
        assertThat(uris).containsEntry("appointment", "lb://APPOINTMENT");
        assertThat(uris).containsKeys("docs-garage", "docs-payment", "docs-user",
                "docs-vehicle", "docs-listings", "docs-order", "docs-appointment");
    }
}
