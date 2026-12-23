package tn.esprit.autoloc.appointement.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.appointement.dto.GarageServiceDto;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Stub Garage : permet de démo S1 sans attendre le microservice GARAGE.
 * Remplacer plus tard par un client Eureka (lb://GARAGE).
 */
@Component
@ConditionalOnProperty(name = "autohub.clients.mode", havingValue = "stub", matchIfMissing = true)
public class StubGarageClient implements GarageClient {

    @Override
    public boolean isMechanicQualified(Long garageId, Long mechanicId, Long serviceId) {
        return mechanicId != null;
    }

    @Override
    public List<SlotAlternativeDto> computeSlots(Long garageId,
                                                 Long serviceId,
                                                 Long preferredMechanicId,
                                                 OffsetDateTime from,
                                                 int limit) {
        List<SlotAlternativeDto> slots = new ArrayList<>();
        Long sameMechanic = preferredMechanicId != null ? preferredMechanicId : 1L;
        Long otherMechanic = sameMechanic + 1;

        // 1er créneau : même mécanicien, +1 jour
        slots.add(SlotAlternativeDto.builder()
                .startAt(from.plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0))
                .endAt(from.plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0))
                .mechanicId(sameMechanic)
                .garageId(garageId)
                .sameMechanic(true)
                .build());

        // 2e : autre mécanicien qualifié, +1 jour après-midi
        slots.add(SlotAlternativeDto.builder()
                .startAt(from.plusDays(1).withHour(14).withMinute(0).withSecond(0).withNano(0))
                .endAt(from.plusDays(1).withHour(15).withMinute(0).withSecond(0).withNano(0))
                .mechanicId(otherMechanic)
                .garageId(garageId)
                .sameMechanic(false)
                .build());

        // 3e : autre mécanicien, +2 jours
        slots.add(SlotAlternativeDto.builder()
                .startAt(from.plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0))
                .endAt(from.plusDays(2).withHour(11).withMinute(0).withSecond(0).withNano(0))
                .mechanicId(otherMechanic)
                .garageId(garageId)
                .sameMechanic(false)
                .build());

        return slots.stream().limit(limit).toList();
    }

    @Override
    public List<GarageServiceDto> getServiceCatalog(Long preferredGarageId) {
        Long garageId = preferredGarageId != null ? preferredGarageId : 1L;
        return List.of(
                GarageServiceDto.builder()
                        .garageId(garageId).serviceId(7L).name("Vidange")
                        .type("OIL_CHANGE").price(new BigDecimal("80.00")).durationMin(60).build(),
                GarageServiceDto.builder()
                        .garageId(garageId).serviceId(8L).name("Freins")
                        .type("BRAKES").price(new BigDecimal("220.00")).durationMin(90).build(),
                GarageServiceDto.builder()
                        .garageId(garageId).serviceId(9L).name("Pneus")
                        .type("TIRES").price(new BigDecimal("350.00")).durationMin(45).build()
        );
    }
}
