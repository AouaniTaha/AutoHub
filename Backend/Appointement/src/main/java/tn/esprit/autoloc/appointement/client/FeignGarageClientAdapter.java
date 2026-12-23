package tn.esprit.autoloc.appointement.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.appointement.client.feign.GarageFeignClient;
import tn.esprit.autoloc.appointement.dto.GarageServiceDto;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Adaptateur réel vers GARAGE via OpenFeign / Eureka.
 * Activé avec autohub.clients.mode=eureka (ou CLIENTS_MODE=eureka).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "autohub.clients.mode", havingValue = "eureka")
public class FeignGarageClientAdapter implements GarageClient {

    private final GarageFeignClient garageFeignClient;

    @Override
    public boolean isMechanicQualified(Long garageId, Long mechanicId, Long serviceId) {
        if (mechanicId == null || serviceId == null) {
            return true;
        }
        Boolean qualified = garageFeignClient.isMechanicQualified(mechanicId, serviceId);
        return Boolean.TRUE.equals(qualified);
    }

    @Override
    public List<SlotAlternativeDto> computeSlots(Long garageId,
                                                 Long serviceId,
                                                 Long preferredMechanicId,
                                                 OffsetDateTime from,
                                                 int limit) {
        if (garageId == null || serviceId == null) {
            return Collections.emptyList();
        }
        List<SlotAlternativeDto> slots = garageFeignClient.computeSlots(
                garageId, serviceId, preferredMechanicId, from, limit);
        return slots != null ? slots : Collections.emptyList();
    }

    @Override
    public List<GarageServiceDto> getServiceCatalog(Long preferredGarageId) {
        Long garageId = preferredGarageId != null ? preferredGarageId : 1L;
        List<GarageServiceDto> catalog = garageFeignClient.getServiceCatalog(garageId);
        return catalog != null ? catalog : Collections.emptyList();
    }
}
