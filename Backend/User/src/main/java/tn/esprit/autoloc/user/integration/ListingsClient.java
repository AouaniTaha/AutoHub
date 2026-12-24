package tn.esprit.autoloc.user.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "listings", fallbackFactory = ListingsClientFallbackFactory.class)
public interface ListingsClient {

    @GetMapping("/api/listings")
    List<RemoteListingDto> searchListings(@RequestParam(required = false) String ville,
                                         @RequestParam(required = false) String categorie,
                                         @RequestParam(required = false) String etat,
                                         @RequestParam(required = false) Double prixMax);

    @GetMapping("/api/listings/{id}")
    RemoteListingDto getListingById(@PathVariable("id") Long id);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RemoteListingDto(Long id, String titre, String categorie, String etat, String type,
                           java.math.BigDecimal prix, Integer ville, Integer stock,
                           Integer stockReserve, String vendeurUuid) {
    }
}
