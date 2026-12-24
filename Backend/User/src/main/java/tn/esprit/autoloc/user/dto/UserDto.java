package tn.esprit.autoloc.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDto {
    private Long id;
    private String uuid;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String address;
    private Boolean active;
    private Boolean suspended;
    private Double sellerRating;
    private Integer totalSales;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
