package tn.esprit.autoloc.gateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Per-client load balancing policies.
 *
 * GARAGE  -> Random (atelier requirement; two instances we own)
 * PAYMENT -> Weighted 3:1 via instance metadata "weight"
 * Everything else keeps the default round robin.
 */
public final class LoadBalancerPolicies {

    private LoadBalancerPolicies() {
    }

    @Configuration
    @LoadBalancerClient(name = "GARAGE", configuration = GarageRandomConfig.class)
    static class GarageClientConfig {
    }

    @Configuration
    @LoadBalancerClient(name = "PAYMENT", configuration = PaymentWeightedConfig.class)
    static class PaymentClientConfig {
    }

    public static class GarageRandomConfig {

        @Bean
        public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                      LoadBalancerClientFactory factory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new RandomLoadBalancer(
                    factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
        }
    }

    public static class PaymentWeightedConfig {

        @Bean
        public ReactorLoadBalancer<ServiceInstance> weightedLoadBalancer(Environment environment,
                                                                        LoadBalancerClientFactory factory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new WeightedServiceInstanceLoadBalancer(
                    factory.getLazyProvider(name, ServiceInstanceListSupplier.class));
        }
    }
}
