package tn.esprit.autoloc.order.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserDto {
    private UUID id;
    private String email;
    private String nom;
    private String prenom;
    private String telephone;
    private String role;
    private String langue;
    private boolean notifEmail;
}
