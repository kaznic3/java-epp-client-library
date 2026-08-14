package kz.newt.eppclient;

import java.io.IOException;
import java.util.Objects;

/**
 * An EPP client failure with an explicit recovery policy.
 * Preflight failures keep the socket usable; protocol failures do not.
 */
public final class EppClientException extends IOException {
    private final EppFailureCategory category;
    private final boolean sessionCorrupted;

    public EppClientException(EppFailureCategory category, String message, boolean sessionCorrupted) {
        super(message);
        this.category = Objects.requireNonNull(category, "category");
        this.sessionCorrupted = sessionCorrupted;
    }

    public EppClientException(EppFailureCategory category, String message, boolean sessionCorrupted,
                              Throwable cause) {
        super(message, cause);
        this.category = Objects.requireNonNull(category, "category");
        this.sessionCorrupted = sessionCorrupted;
    }

    public EppFailureCategory category() {
        return category;
    }

    public boolean sessionCorrupted() {
        return sessionCorrupted;
    }
}
