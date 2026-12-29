package org.example.gateway.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.DefaultResponse;
import org.springframework.cloud.client.loadbalancer.EmptyResponse;
import org.springframework.cloud.client.loadbalancer.Request;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import org.springframework.cloud.loadbalancer.core.NoopServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.RoundRobinLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Configures distinct load balancing algorithms per downstream service:
 * - vehicles: RandomLoadBalancer
 * - listings: FirstAvailableLoadBalancer (custom algorithm other than RoundRobin/Random)
 * - order, payment, appointment, garage, usernet: RoundRobinLoadBalancer
 */
@Configuration
@LoadBalancerClients({
        @LoadBalancerClient(name = "vehicles", configuration = LoadBalancerConfig.RandomConfig.class),
        @LoadBalancerClient(name = "listings", configuration = LoadBalancerConfig.FirstAvailableConfig.class),
        @LoadBalancerClient(name = "order", configuration = LoadBalancerConfig.RoundRobinConfig.class),
        @LoadBalancerClient(name = "payment", configuration = LoadBalancerConfig.RoundRobinConfig.class),
        @LoadBalancerClient(name = "appointment", configuration = LoadBalancerConfig.RoundRobinConfig.class),
        @LoadBalancerClient(name = "garage", configuration = LoadBalancerConfig.RoundRobinConfig.class),
        @LoadBalancerClient(name = "usernet", configuration = LoadBalancerConfig.RoundRobinConfig.class)
})
public class LoadBalancerConfig {

    public static class RoundRobinConfig {
        @Bean
        public ReactorServiceInstanceLoadBalancer roundRobinLoadBalancer(
                Environment environment,
                LoadBalancerClientFactory loadBalancerClientFactory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new RoundRobinLoadBalancer(
                    loadBalancerClientFactory.getLazyProvider(name, ServiceInstanceListSupplier.class),
                    name
            );
        }
    }

    public static class RandomConfig {
        @Bean
        public ReactorServiceInstanceLoadBalancer randomLoadBalancer(
                Environment environment,
                LoadBalancerClientFactory loadBalancerClientFactory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new RandomLoadBalancer(
                    loadBalancerClientFactory.getLazyProvider(name, ServiceInstanceListSupplier.class),
                    name
            );
        }
    }

    public static class FirstAvailableConfig {
        @Bean
        public ReactorServiceInstanceLoadBalancer firstAvailableLoadBalancer(
                Environment environment,
                LoadBalancerClientFactory loadBalancerClientFactory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new FirstAvailableLoadBalancer(
                    loadBalancerClientFactory.getLazyProvider(name, ServiceInstanceListSupplier.class)
            );
        }
    }

    /**
     * Custom load balancer that always routes to the first healthy instance in the list.
     */
    static class FirstAvailableLoadBalancer implements ReactorServiceInstanceLoadBalancer {
        private final ObjectProvider<ServiceInstanceListSupplier> supplierProvider;

        FirstAvailableLoadBalancer(ObjectProvider<ServiceInstanceListSupplier> supplierProvider) {
            this.supplierProvider = supplierProvider;
        }

        @Override
        public Mono<Response<ServiceInstance>> choose(Request request) {
            ServiceInstanceListSupplier supplier = supplierProvider.getIfAvailable(NoopServiceInstanceListSupplier::new);
            return supplier.get(request).next().map(this::pickFirst);
        }

        private Response<ServiceInstance> pickFirst(List<ServiceInstance> instances) {
            if (instances == null || instances.isEmpty()) {
                return new EmptyResponse();
            }
            return new DefaultResponse(instances.get(0));
        }
    }
}
