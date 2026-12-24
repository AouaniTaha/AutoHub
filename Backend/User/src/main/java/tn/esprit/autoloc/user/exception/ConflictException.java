package tn.esprit.autoloc.listings.exception;

// 409 : stock insuffisant, transition interdite (INVALID_STATUS), doublon...
public class ConflictException extends RuntimeException {

    private final String code;

    public ConflictException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
