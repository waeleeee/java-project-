package util;

/** Thrown when the current user is not allowed to perform an action (mapped to HTTP 403). */
public class AccessDeniedException extends RuntimeException {
    public AccessDeniedException(String message) {
        super(message);
    }
}
