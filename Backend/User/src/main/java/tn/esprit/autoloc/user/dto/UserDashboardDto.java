package tn.esprit.autoloc.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDashboardDto {
    private UserDto user;
    private List<VehicleSummaryDto> vehicles;
    private List<OrderSummaryDto> orders;
    private List<ListingSummaryDto> listings;
    private Integer totalPublishedVehicles;
    private Integer totalActiveOrders;
    private Integer totalListings;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleSummaryDto {
        private Long id;
        private String vin;
        private String brand;
        private String model;
        private String status;
        private java.math.BigDecimal price;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderSummaryDto {
        private Long id;
        private String status;
        private Double totalAmount;
        private String createdAt;
        private Integer itemCount;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ListingSummaryDto {
        private Long id;
        private String titre;
        private String categorie;
        private java.math.BigDecimal prix;
        private String etat;
    }
}

