package tn.esprit.autoloc.garage.client;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The Vehicle service answered 404: the requested vehicle does not exist. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class VehicleNotFoundException extends RuntimeException {

    public VehicleNotFoundException(long vehicleId) {
        super("Véhicule introuvable : " + vehicleId);
    }
}
