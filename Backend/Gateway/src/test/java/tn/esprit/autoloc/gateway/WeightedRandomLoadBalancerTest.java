package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import tn.esprit.autoloc.gateway.config.WeightedRandomLoadBalancer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WeightedRandomLoadBalancerTest {

    private ServiceInstance instance(int port, int weight) {
        Map<String, String> md = new HashMap<>();
        md.put("weight", String.valueOf(weight));
        return new DefaultServiceInstance("id-" + port, "PAYMENT", "localhost", port, false, md);
    }

    @Test
    void heavyInstanceIsChosenClearlyMoreOften() {
        List<ServiceInstance> instances = List.of(instance(8087, 3), instance(8088, 1));
        WeightedRandomLoadBalancer lb = new WeightedRandomLoadBalancer();

        int heavy = 0;
        for (int i = 0; i < 400; i++) {
            if (lb.choose(instances).getPort() == 8087) heavy++;
        }
        assertThat(heavy).isBetween(240, 360);
    }

    @Test
    void singleInstanceIsAlwaysChosen() {
        WeightedRandomLoadBalancer lb = new WeightedRandomLoadBalancer();
        ServiceInstance only = instance(8087, 5);
        for (int i = 0; i < 10; i++) {
            assertThat(lb.choose(List.of(only))).isSameAs(only);
        }
    }

    @Test
    void missingWeightDefaultsToOne() {
        ServiceInstance a = new DefaultServiceInstance("a", "PAYMENT", "localhost", 8087, false);
        ServiceInstance b = new DefaultServiceInstance("b", "PAYMENT", "localhost", 8088, false);
        WeightedRandomLoadBalancer lb = new WeightedRandomLoadBalancer();

        int aCount = 0;
        for (int i = 0; i < 400; i++) {
            if (lb.choose(List.of(a, b)).getPort() == 8087) aCount++;
        }
        assertThat(aCount).isBetween(140, 260);
    }
}
