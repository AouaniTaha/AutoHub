package tn.esprit.autoloc.appointement.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Requête pour la réservation vérifiée et chiffrée côté serveur (appel sync VEHICLE + GARAGE).
 * Le prix, le nom du service, la durée (endAt) et le snapshot véhicule sont calculés côté serveur.
 */
@Data
public class VerifiedBookingRequest {

    @NotNull(message = "customerId est obligatoire")
    private UUID customerId;

    @NotNull(message = "vehicleId est obligatoire")
    private Long vehicleId;

    @NotNull(message = "garageId est obligatoire")
    private Long garageId;

    @NotNull(message = "serviceId est obligatoire")
    private Long serviceId;

    private Long mechanicId;

    @NotNull(message = "startAt est obligatoire")
    private OffsetDateTime startAt;

    private Long orderId;
}
