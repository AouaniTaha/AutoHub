package tn.esprit.autoloc.appointement.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.esprit.autoloc.appointement.dto.ApiErrorResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrorResponse.builder()
                .code("NOT_FOUND")
                .message(ex.getMessage())
                .build());
    }

    @ExceptionHandler(SlotTakenException.class)
    public ResponseEntity<ApiErrorResponse> handleSlotTaken(SlotTakenException ex) {
        String alternativesUrl = ex.getAppointmentId() != null
                ? "/api/appointments/" + ex.getAppointmentId() + "/alternatives"
                : null;
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorResponse.builder()
                .code("SLOT_TAKEN")
                .message(ex.getMessage())
                .alternativesUrl(alternativesUrl)
                .alternatives(ex.getAlternatives())
                .build());
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorResponse> handleBusiness(BusinessException ex) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.builder()
                .code(ex.getCode())
                .message(ex.getMessage())
                .build());
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<ApiErrorResponse> handleIllegal(RuntimeException ex) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.builder()
                .code("BUSINESS_RULE")
                .message(ex.getMessage())
                .build());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getField() + " : " + err.getDefaultMessage())
                .orElse("Requête invalide");
        return ResponseEntity.badRequest().body(ApiErrorResponse.builder()
                .code("VALIDATION_ERROR")
                .message(message)
                .build());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleOther(Exception ex) {
        log.error("Erreur non gérée", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiErrorResponse.builder()
                .code("INTERNAL_ERROR")
                .message(ex.getClass().getSimpleName() + " : " + ex.getMessage())
                .build());
    }
}
