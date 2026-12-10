package tn.esprit.autoloc.appointement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlotAlternativeDto {
    private OffsetDateTime startAt;
    private OffsetDateTime endAt;
    private Long mechanicId;
    private Long garageId;
    private boolean sameMechanic;
}
