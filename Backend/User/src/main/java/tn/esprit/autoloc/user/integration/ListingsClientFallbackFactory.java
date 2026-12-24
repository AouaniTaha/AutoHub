package tn.esprit.autoloc.user.integration;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class ListingsClientFallbackFactory implements FallbackFactory<ListingsClient> {

    @Override
    public ListingsClient create(Throwable cause) {
        return new ListingsClient() {
            @Override
            public List<RemoteListingDto> searchListings(String ville, String categorie, String etat, Double prixMax) {
                // Return empty list when Listings service is unavailable
                return Collections.emptyList();
            }

            @Override
            public RemoteListingDto getListingById(Long id) {
                // Return null when Listings service is unavailable
                return null;
            }
        };
    }
}
