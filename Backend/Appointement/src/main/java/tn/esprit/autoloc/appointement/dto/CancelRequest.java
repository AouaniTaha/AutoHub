package tn.esprit.autoloc.appointement.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class CancelRequest {
    private String reason;
    private UUID changedBy;
}
