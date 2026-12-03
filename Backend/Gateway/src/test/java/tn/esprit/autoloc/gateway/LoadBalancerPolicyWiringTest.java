package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import tn.esprit.autoloc.gateway.config.LoadBalancerPolicies;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The per-client policy is declared by annotation; if an annotation disappears or
 * names the wrong client, that service silently falls back to round robin. Assert
 * the declaration itself rather than a lazily built child context.
 */
class LoadBalancerPolicyWiringTest {

    private Map<String, Class<?>[]> declaredPolicies() {
        return Arrays.stream(LoadBalancerPolicies.class.getDeclaredClasses())
                .flatMap(type -> Arrays.stream(type.getAnnotationsByType(LoadBalancerClient.class)))
                .collect(Collectors.toMap(LoadBalancerClient::name, LoadBalancerClient::configuration));
    }

    @Test
    void garageIsDeclaredAsRandom() {
        assertThat(declaredPolicies()).containsKey("GARAGE");
        assertThat(declaredPolicies().get("GARAGE"))
                .containsExactly(LoadBalancerPolicies.GarageRandomConfig.class);
    }

    @Test
    void paymentIsDeclaredAsWeighted() {
        assertThat(declaredPolicies()).containsKey("PAYMENT");
        assertThat(declaredPolicies().get("PAYMENT"))
                .containsExactly(LoadBalancerPolicies.PaymentWeightedConfig.class);
    }

    @Test
    void onlyGarageAndPaymentOverrideTheDefault() {
        List<String> overridden = declaredPolicies().keySet().stream().sorted().toList();
        assertThat(overridden).containsExactly("GARAGE", "PAYMENT");
    }
}
