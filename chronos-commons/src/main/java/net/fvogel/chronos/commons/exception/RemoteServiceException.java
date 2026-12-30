package net.fvogel.chronos.commons.exception;

/**
 * A remote service (another Chronos service or an external API) answered with an error or with a response that
 * cannot be read. Mapped to 502 Bad Gateway.
 */
public class RemoteServiceException extends RuntimeException {
    public RemoteServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
