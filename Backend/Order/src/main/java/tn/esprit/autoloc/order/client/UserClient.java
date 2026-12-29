package tn.esprit.autoloc.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.autoloc.order.client.dto.UserDto;

import java.util.UUID;

@FeignClient(name = "USERNET", url = "${feign.client.url.user:}", path = "/api/users")
public interface UserClient {

    /**
     * Aligne avec GET /api/users/uuid/{uuid} expose par le microservice USER.
     */
    @GetMapping("/uuid/{uuid}")
    UserDto getUserById(@PathVariable("uuid") UUID uuid);
}
