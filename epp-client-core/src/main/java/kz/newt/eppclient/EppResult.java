package kz.newt.eppclient;

import java.util.List;

/**
 * One EPP result code, its server text and the elements the server rejected.
 *
 * @param code Numeric EPP result code returned by the server.
 * @param message Human-readable result message returned by the server.
 * @param details Extended error details associated with the result.
 */
public record EppResult(int code, String message, List<EppExtendedError> details) {
    public EppResult {
        message = message == null ? "" : message;
        details = details == null ? List.of() : List.copyOf(details);
    }

    public EppResult(int code, String message) {
        this(code, message, List.of());
    }

    public boolean success() {
        return code >= 1000 && code < 2000;
    }

    public boolean endsSession() {
        return code == 1500 || (code >= 2500 && code < 2600);
    }
}
