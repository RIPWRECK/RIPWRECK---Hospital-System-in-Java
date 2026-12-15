package hospital.error;

/** A validation failure, reported as HTTP 400. */
public class ValidationException extends AppException {

    /** @param message safe, user-readable message */
    public ValidationException(String message) {
        super(400, message);
    }
}
