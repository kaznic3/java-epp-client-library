package kz.newt.eppclient;

import java.io.IOException;

/** Transport, state or XML failure for which no valid EPP reply exists. */
public final class EppClientException extends IOException {
    public EppClientException(String message) {
        super(message);
    }

    public EppClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
