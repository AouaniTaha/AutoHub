package tn.esprit.autoloc.gateway.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.DefaultResponse;
import org.springframework.cloud.client.loadbalancer.EmptyResponse;
import org.springframework.cloud.client.loadbalancer.Request;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * LoadBalancer implementation backed by {@link WeightedRandomLoadBalancer}.
 * Weight comes from instance metadata "weight" (default 1).
 *
 * Takes a lazy provider, exactly like {@code RandomLoadBalancer}, so it can be
 * constructed before the named child context is registered.
 */
public class WeightedServiceInstanceLoadBalancer implements ReactorServiceInstanceLoadBalancer {

    private final ObjectProvider<ServiceInstanceListSupplier> supplierProvider;
    private final WeightedRandomLoadBalancer delegate = new WeightedRandomLoadBalancer();

    public WeightedServiceInstanceLoadBalancer(ObjectProvider<ServiceInstanceListSupplier> supplierProvider) {
        this.supplierProvider = supplierProvider;
    }

    @Override
    public Mono<Response<ServiceInstance>> choose(Request request) {
        ServiceInstanceListSupplier supplier = supplierProvider.getIfAvailable();
        if (supplier == null) {
            return Mono.just(new EmptyResponse());
        }
        return supplier.get().next().map(this::pick);
    }

    private Response<ServiceInstance> pick(List<ServiceInstance> instances) {
        ServiceInstance chosen = delegate.choose(instances);
        if (chosen == null) {
            return new EmptyResponse();
        }
        return new DefaultResponse(chosen);
    }
}
