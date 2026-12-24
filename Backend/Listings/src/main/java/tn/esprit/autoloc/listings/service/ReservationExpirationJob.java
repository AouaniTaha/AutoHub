package tn.esprit.autoloc.listings.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.listings.config.ListingsProperties;
import tn.esprit.autoloc.listings.enums.StatutReservation;
import tn.esprit.autoloc.listings.repository.ReservationRepository;

import java.time.Instant;
import java.util.List;

/**
 * A2 : toutes les minutes, libere les reservations RESERVED plus vieilles que listings.reservation.ttl.
 * Chaque reservation est traitee dans sa propre transaction (ReservationService.expire) :
 * une erreur sur l'une n'empeche pas les autres.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReservationExpirationJob {

    private final ReservationRepository repo;
    private final ReservationService reservations;
    private final ListingsProperties props;

    @Scheduled(fixedDelayString = "${listings.reservation.expiry-check-ms:60000}",
               initialDelayString = "${listings.reservation.expiry-check-ms:60000}")
    public void expireStaleReservations() {
        Instant limit = Instant.now().minus(props.reservation().ttl());
        List<Long> ids = repo.findIdsByStatutCreatedBefore(
                StatutReservation.RESERVED, limit, PageRequest.of(0, props.reservation().batchSize()));
        if (ids.isEmpty()) {
            return;
        }
        int expired = 0;
        for (Long id : ids) {
            try {
                if (reservations.expire(id)) {
                    expired++;
                }
            } catch (Exception e) {
                log.warn("Expiration de la reservation {} impossible : {}", id, e.toString());
            }
        }
        log.info("{} reservation(s) expiree(s) sur {} candidate(s)", expired, ids.size());
    }
}
