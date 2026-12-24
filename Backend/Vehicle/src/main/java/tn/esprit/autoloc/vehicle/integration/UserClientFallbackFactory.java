package tn.esprit.autoloc.vehicle.integration;

import feign.FeignException;
import org.springframework.stereotype.Component;
import org.springframework.cloud.openfeign.FallbackFactory;
import tn.esprit.autoloc.vehicle.exception.ResourceNotFoundException;
import tn.esprit.autoloc.vehicle.exception.UserServiceUnavailableException;

@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    @Override
    public UserClient create(Throwable cause) {
        return id -> {
            if (cause instanceof FeignException.NotFound) {
                throw new ResourceNotFoundException("User not found with id: " + id);
            }
            throw new UserServiceUnavailableException("User service is unavailable", cause);
        };
    }
}
