package tn.esprit.autoloc.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SellerReputationDto {
    private Long userId;
    private String userUuid;
    private String firstName;
    private String lastName;
    private Double currentRating;
    private Integer totalSales;
    private Integer totalVehiclesSold;
    private Integer completedOrders;
    private Double averageOrderValue;
    private String reputationLevel;

    public static String calculateReputationLevel(Double rating, Integer totalSales) {
        if (rating == null || totalSales == null) {
            return "NEW";
        }
        if (rating >= 4.8 && totalSales >= 20) {
            return "TOP_SELLER";
        } else if (rating >= 4.5 && totalSales >= 10) {
            return "TRUSTED";
        } else if (rating >= 4.0 && totalSales >= 5) {
            return "RELIABLE";
        } else if (rating >= 3.5) {
            return "AVERAGE";
        } else {
            return "BELOW_AVERAGE";
        }
    }
}
