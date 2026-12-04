package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class PaymentFallbackFilterTest {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void paymentRouteIsAnsweredWith200FallbackWhenDownstreamIsUnavailable() {
        webTestClient.get().uri("/payment/api/payments")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Fallback", "PAYMENT")
                .expectBody()
                .jsonPath("$.status").isEqualTo("DOWN")
                .jsonPath("$.service").isEqualTo("PAYMENT");
    }

    @Test
    void nonPaymentPathsAreNotIntercepted() {
        webTestClient.get().uri("/fallback/payment")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.service").isEqualTo("PAYMENT");
    }
}
