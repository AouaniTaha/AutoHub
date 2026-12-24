package tn.esprit.autoloc.user.integration;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class VehicleClientFallbackFactory implements FallbackFactory<VehicleClient> {

    @Override
    public VehicleClient create(Throwable cause) {
        return new VehicleClient() {
            @Override
            public List<RemoteVehicleDto> getVehiclesByOwner(Long ownerId) {
                // Return empty list when Vehicle service is unavailable
                return Collections.emptyList();
            }
        };
    }
}
