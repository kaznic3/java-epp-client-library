package kz.kaznic.eppclient;

import java.util.List;

/**
 * One EPP result code, its server text and the elements the server rejected.
 *
 * @param code Numeric EPP result code returned by the server.
 * @param message Human-readable result message returned by the server.
 * @param details Extended error details associated with the result.
 */
public record EppResult(int code, String message, List<EppExtendedError> details) {
    /** Replaces a null message with an empty string and copies the details. */
    public EppResult {
        message = message == null ? "" : message;
        details = details == null ? List.of() : List.copyOf(details);
    }

    /**
     * Creates a result without extended error details.
     *
     * @param code four-digit EPP result code
     * @param message server message text, or null
     */
    public EppResult(int code, String message) {
        this(code, message, List.of());
    }

    /**
     * Indicates whether the code is in the RFC 5730 success range 1000..1999.
     *
     * @return true for a success code
     */
    public boolean success() {
        return code >= 1000 && code < 2000;
    }

    /**
     * Indicates whether the code closes the session: 1500 (logout) or 25xx (server closes).
     *
     * @return true when the server ends the session with this result
     */
    public boolean endsSession() {
        return code == 1500 || (code >= 2500 && code < 2600);
    }
}
