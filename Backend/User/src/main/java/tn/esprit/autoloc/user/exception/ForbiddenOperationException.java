package tn.esprit.autoloc.listings.exception;

// 403 : l'utilisateur existe mais n'a pas le droit (compte inactif, role insuffisant...)
public class ForbiddenOperationException extends RuntimeException {

    private final String code;

    public ForbiddenOperationException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
