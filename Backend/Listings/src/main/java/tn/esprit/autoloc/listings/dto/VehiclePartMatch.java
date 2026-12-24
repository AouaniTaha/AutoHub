package tn.esprit.autoloc.listings.dto;

import tn.esprit.autoloc.listings.entity.Annonce;

import java.util.List;

/** S2 : une annonce compatible avec le vehicule, avec son score et les raisons de son classement. */
public record VehiclePartMatch(Annonce annonce, int score, List<String> raisons) {
}
