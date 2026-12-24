package tn.esprit.autoloc.vehicle.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ReservationSummaryDto(Long vehicleId, Long orderId, Long paymentId,
                                    Long buyerId, BigDecimal depositAmount,
                                    LocalDateTime reservationExpiresAt) {
}
