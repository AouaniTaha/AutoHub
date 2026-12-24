package tn.esprit.autoloc.appointement.exception;

import lombok.Getter;
import tn.esprit.autoloc.appointement.dto.SlotAlternativeDto;

import java.util.List;
import java.util.UUID;

@Getter
public class SlotTakenException extends RuntimeException {

    private final UUID appointmentId;
    private final List<SlotAlternativeDto> alternatives;

    public SlotTakenException(UUID appointmentId, List<SlotAlternativeDto> alternatives) {
        super("Créneau indisponible");
        this.appointmentId = appointmentId;
        this.alternatives = alternatives;
    }
}
