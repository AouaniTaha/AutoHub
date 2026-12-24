package tn.esprit.autoloc.appointement.client;

import tn.esprit.autoloc.appointement.dto.GarageServiceDto;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Contrat d'appel synchrone vers le microservice GARAGE.
 * Implémentation actuelle = stub local (en attendant les endpoints du binôme).
 */
public interface GarageClient {

    boolean isMechanicQualified(Long garageId, Long mechanicId, Long serviceId);

    List<SlotAlternativeDto> computeSlots(Long garageId,
                                          Long serviceId,
                                          Long preferredMechanicId,
                                          OffsetDateTime from,
                                          int limit);

    List<GarageServiceDto> getServiceCatalog(Long preferredGarageId);
}
