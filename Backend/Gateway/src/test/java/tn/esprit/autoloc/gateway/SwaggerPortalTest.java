package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class SwaggerPortalTest {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void portalRedirectsToSwaggerUi() {
        var response = rest.getForEntity("/swagger-ui.html", String.class);
        assertThat(response.getStatusCode().is3xxRedirection()
                || response.getStatusCode().is2xxSuccessful()).isTrue();
    }

    @Test
    void portalConfigListsEverySpringService() {
        String config = rest.getForObject("/v3/api-docs/swagger-config", String.class);
        assertThat(config).contains("/garage/v3/api-docs", "/payment/v3/api-docs",
                "/user/v3/api-docs", "/vehicle/v3/api-docs", "/listings/v3/api-docs",
                "/order/v3/api-docs", "/appointment/v3/api-docs");
    }
}
