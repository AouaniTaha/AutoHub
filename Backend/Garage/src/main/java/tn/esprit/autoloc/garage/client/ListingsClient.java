package tn.esprit.autoloc.garage.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.autoloc.garage.client.dto.ListingDto;
import tn.esprit.autoloc.garage.client.dto.ListingPageDto;

/**
 * LISTINGS microservice. Resolved through Eureka by default; the deployed instance
 * currently advertises an unreachable VM address, so {@code garage.listings.url}
 * can pin the real one.
 */
@FeignClient(name = "LISTINGS", path = "/api", url = "${garage.listings.url:}")
public interface ListingsClient {

    @GetMapping("/listings")
    ListingPageDto search(@RequestParam(value = "categorie", required = false) String categorie,
                          @RequestParam(value = "ville", required = false) String ville,
                          @RequestParam(value = "page", defaultValue = "0") int page,
                          @RequestParam(value = "size", defaultValue = "50") int size);

    @GetMapping("/listings/{id}")
    ListingDto byId(@PathVariable("id") long id);
}
