package tn.esprit.autoloc.garage.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Response of APPOINTMENT POST /api/appointments and GET /api/appointments/{id}.
 *
 * <p>APPOINTMENT identifies a garage, service and mechanic with {@code Long} values
 * while Garage owns {@link UUID}s. {@link tn.esprit.autoloc.garage.domain.ExternalRef}
 * holds the mapping between the two; it is not a shared identifier.
 */
public record AppointmentDto(
        UUID id,
        UUID customerId,
        Long vehicleId,
        Long garageId,
        UUID garageOwnerId,
        Long serviceId,
        String serviceName,
        BigDecimal price,
        Long mechanicId,
        UUID mechanicUserId,
        String startAt,
        String endAt,
        String status,
        boolean vehicleVerified,
        String cancelReason) {
}
