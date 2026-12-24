package tn.esprit.autoloc.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.autoloc.order.client.dto.UserDto;

import java.util.UUID;

@FeignClient(name = "user", url = "${feign.client.url.user:}", path = "/api/users")
public interface UserClient {

    @GetMapping("/{id}")
    UserDto getUserById(@PathVariable("id") UUID id);
}
