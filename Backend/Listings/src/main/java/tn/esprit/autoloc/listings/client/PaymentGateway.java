package tn.esprit.autoloc.listings.client;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.autoloc.listings.client.dto.SellerPaymentStatsDto;
import tn.esprit.autoloc.listings.exception.ServiceUnavailableException;

import java.util.Optional;

/** 404 distant -> Optional vide ; toute autre erreur (timeout, circuit ouvert, 5xx) -> 503. */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentGateway {

    private final PaymentClient client;

    public Optional<SellerPaymentStatsDto> sellerStats(String sellerId) {
        try {
            return Optional.ofNullable(client.sellerStats(sellerId));
        } catch (FeignException.NotFound e) {
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("Appel Payment (stats vendeur {}) en echec : {}", sellerId, e.toString());
            throw new ServiceUnavailableException("PAYMENT_SERVICE_UNAVAILABLE",
                    "Le service de paiement est indisponible, reessayez plus tard");
        }
    }
}
