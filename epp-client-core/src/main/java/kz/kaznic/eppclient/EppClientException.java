package kz.kaznic.eppclient;

import java.io.IOException;

/** Transport, state or XML failure for which no valid EPP reply exists. */
public final class EppClientException extends IOException {
    /**
     * Creates an exception with a diagnostic message.
     *
     * @param message description of the failure; must not contain secrets
     */
    public EppClientException(String message) {
        super(message);
    }

    /**
     * Creates an exception with a diagnostic message and its cause.
     *
     * @param message description of the failure; must not contain secrets
     * @param cause underlying failure
     */
    public EppClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
