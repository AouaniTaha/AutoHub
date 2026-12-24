package tn.esprit.autoloc.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.List;

/** Feign client mapped to the LISTINGS API currently published by Swagger. */
@FeignClient(name = "listings", url = "${payment.services.listings-url:}", path = "/api")
public interface ListingsClient {

    @GetMapping("/listings/{id}")
    ListingDetails getListing(@PathVariable("id") Long id);

    @GetMapping("/reservations")
    ReservationPage searchReservations(@RequestParam("orderId") String orderId,
                                       @RequestParam("page") int page,
                                       @RequestParam("size") int size);

    record ListingDetails(Long id, String etat, String type, BigDecimal prix, Integer stock,
                          Integer stockReserve, Boolean visible) {
    }

    record ReservationDetails(Long id, String orderId, Long annonceId, Integer quantite, String statut) {
    }

    record ReservationPage(List<ReservationDetails> content, int totalPages, long totalElements) {
    }

}
