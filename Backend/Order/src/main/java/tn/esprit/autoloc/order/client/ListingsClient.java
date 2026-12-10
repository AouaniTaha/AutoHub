package tn.esprit.autoloc.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.autoloc.order.client.dto.ListingDto;
import tn.esprit.autoloc.order.client.dto.StockReservationRequest;
import tn.esprit.autoloc.order.client.dto.StockReservationResponse;

@FeignClient(name = "LISTINGS", url = "${feign.client.url.listings:}")
public interface ListingsClient {

    @GetMapping("/api/listings/{id}")
    ListingDto getListingById(@PathVariable("id") Long id);

    @PostMapping("/api/listings/{id}/reserve")
    StockReservationResponse reserveStock(@PathVariable("id") Long id,
                                          @RequestBody StockReservationRequest request);

    @PatchMapping("/api/reservations/{id}/release")
    void releaseReservation(@PathVariable("id") String reservationId);
}
