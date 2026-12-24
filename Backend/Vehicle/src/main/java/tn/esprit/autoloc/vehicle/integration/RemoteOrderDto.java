package tn.esprit.autoloc.vehicle.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RemoteOrderDto(Long id, String buyerId, Double totalAmount, String status,
                              List<OrderItem> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderItem(Long id, Long listingId, String titleSnapshot, String sellerId,
                            Double unitPrice, Integer quantity, String reservationId) {
    }
}
