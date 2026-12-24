package tn.esprit.autoloc.appointement.client.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.autoloc.appointement.dto.GarageServiceDto;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Client OpenFeign vers le microservice GARAGE (résolu via Eureka).
 * L'URL directe peut être surchargée via autohub.clients.garage.url (ex. tests locaux).
 */
@FeignClient(
        name = "${autohub.clients.garage.service-id:GARAGE}",
        url = "${autohub.clients.garage.url:}",
        path = "/api"
)
public interface GarageFeignClient {

    @GetMapping("/mechanics/{mechanicId}/qualified")
    Boolean isMechanicQualified(@PathVariable("mechanicId") Long mechanicId,
                                @RequestParam("serviceId") Long serviceId);

    @GetMapping("/garages/{garageId}/slots")
    List<SlotAlternativeDto> computeSlots(
            @PathVariable("garageId") Long garageId,
            @RequestParam("serviceId") Long serviceId,
            @RequestParam(value = "preferredMechanicId", required = false) Long preferredMechanicId,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam(value = "limit", defaultValue = "5") int limit);

    @GetMapping("/garages/{garageId}/services")
    List<GarageServiceDto> getServiceCatalog(@PathVariable("garageId") Long garageId);
}
