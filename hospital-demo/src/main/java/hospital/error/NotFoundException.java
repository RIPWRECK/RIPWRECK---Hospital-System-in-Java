package hospital.error;

/** A missing record, reported as HTTP 404. */
public class NotFoundException extends AppException {

    /** @param message safe, user-readable message */
    public NotFoundException(String message) {
        super(404, message);
    }
}
