package tn.esprit.autoloc.gateway.config;

import org.springframework.cloud.client.ServiceInstance;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Picks an instance with probability proportional to its "weight" metadata
 * (default 1), so a 3:1 split is visible in a single run.
 */
public class WeightedRandomLoadBalancer {

    public ServiceInstance choose(List<ServiceInstance> instances) {
        if (instances == null || instances.isEmpty()) {
            return null;
        }
        if (instances.size() == 1) {
            return instances.get(0);
        }
        int total = 0;
        for (ServiceInstance instance : instances) {
            total += weightOf(instance);
        }
        int target = ThreadLocalRandom.current().nextInt(total);
        int cursor = 0;
        for (ServiceInstance instance : instances) {
            cursor += weightOf(instance);
            if (target < cursor) {
                return instance;
            }
        }
        return instances.get(instances.size() - 1);
    }

    private int weightOf(ServiceInstance instance) {
        String raw = instance.getMetadata() == null ? null : instance.getMetadata().get("weight");
        if (raw == null) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
