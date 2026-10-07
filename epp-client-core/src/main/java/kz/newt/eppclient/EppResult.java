package kz.newt.eppclient;

import java.util.List;

/** One primary EPP result code, its server text and the elements the server rejected. */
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
