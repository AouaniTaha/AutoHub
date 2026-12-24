package tn.esprit.autoloc.garage.client.dto;

import java.util.List;

/** Spring Data Page returned by LISTINGS. */
public record ListingPageDto(
        List<ListingDto> content,
        int totalElements,
        int number,
        int size) {
}
