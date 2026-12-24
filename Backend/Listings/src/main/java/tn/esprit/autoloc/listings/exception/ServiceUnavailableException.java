package tn.esprit.autoloc.listings.exception;

// 503 : un microservice appele (User, Vehicle, Order) ne repond pas ou son circuit est ouvert
public class ServiceUnavailableException extends RuntimeException {

    private final String code;

    public ServiceUnavailableException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
