package tn.esprit.autoloc.listings.client;

import org.springframework.stereotype.Component;
import tn.esprit.autoloc.listings.client.dto.UserDto;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Fournisseur local de donnees utilisateur factices (remplace l'appel Feign vers User).
 *
 * Profils predefinis pour les tests/demos + profil vendeur actif par defaut pour tout autre ID
 * (sauf les IDs commencant par "missing" ou "unknown" qui simulent un utilisateur introuvable).
 */
@Component
public class DummyUserDirectory {

    private static final Map<String, UserDto> PROFILES = Map.ofEntries(
            Map.entry("seller-1", new UserDto("seller-1", "Garage Nord", "SELLER", "ACTIVE", true,
                    LocalDateTime.now().minusMonths(15))),
            Map.entry("seller-top", new UserDto("seller-top", "ProAuto", "PRO_SELLER", "ACTIVE", true,
                    LocalDateTime.now().minusMonths(18))),
            Map.entry("seller-unv", new UserDto("seller-unv", "Particulier", "SELLER", "ACTIVE", false,
                    LocalDateTime.now().minusMonths(2))),
            Map.entry("inactive-1", new UserDto("inactive-1", "Suspended", "SELLER", "SUSPENDED", true,
                    LocalDateTime.now().minusMonths(6))),
            Map.entry("buyer-only", new UserDto("buyer-only", "Buyer", "BUYER", "ACTIVE", true,
                    LocalDateTime.now().minusMonths(4))),
            Map.entry("buyer-1", new UserDto("buyer-1", "Ali", "BUYER", "ACTIVE", true,
                    LocalDateTime.now().minusMonths(8))),
            Map.entry("buyer-2", new UserDto("buyer-2", "Nour", "BUYER", "ACTIVE", true,
                    LocalDateTime.now().minusMonths(5))),
            Map.entry("u9", new UserDto("u9", "AutoPieces Tunis", "SELLER", "ACTIVE", true,
                    LocalDateTime.now().minusMonths(14))),
            Map.entry("u42", new UserDto("u42", "Karim", "BUYER", "ACTIVE", true,
                    LocalDateTime.now().minusMonths(10)))
    );

    public Optional<UserDto> find(String userId) {
        if (userId == null || userId.isBlank()) {
            return Optional.empty();
        }
        String normalized = userId.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("missing") || normalized.startsWith("unknown")) {
            return Optional.empty();
        }
        UserDto predefined = PROFILES.get(userId);
        if (predefined != null) {
            return Optional.of(predefined);
        }
        return Optional.of(new UserDto(userId, "Utilisateur " + userId, "SELLER", "ACTIVE", true,
                LocalDateTime.now().minusMonths(6)));
    }
}
