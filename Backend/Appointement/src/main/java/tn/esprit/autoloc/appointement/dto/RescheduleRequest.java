package tn.esprit.autoloc.appointement.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class RescheduleRequest {

    @NotNull(message = "startAt est obligatoire")
    private OffsetDateTime startAt;

    private OffsetDateTime endAt;

    private Long mechanicId;

    private UUID changedBy;
}
