package hospital.error;

/** Base unchecked application exception with an HTTP status. */
public class AppException extends RuntimeException {

    private final int status;

    /** @param message safe message */
    public AppException(String message) {
        this(500, message);
    }

    /** @param message safe message @param cause cause */
    public AppException(String message, Throwable cause) {
        this(500, message, cause);
    }

    /** @param status HTTP status @param message safe message */
    public AppException(int status, String message) {
        super(message);
        this.status = status;
    }

    /** @param status HTTP status @param message safe message @param cause cause */
    public AppException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    /** @return HTTP status */
    public int status() {
        return status;
    }
}
