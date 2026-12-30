package net.fvogel.chronos.commons.exception;

/**
 * A remote service (another Chronos service or an external API) could not be reached or did not answer in time.
 * Mapped to 503 Service Unavailable.
 */
public class RemoteServiceUnavailableException extends RuntimeException {
    public RemoteServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
