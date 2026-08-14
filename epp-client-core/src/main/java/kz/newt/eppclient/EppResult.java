package kz.newt.eppclient;

import java.util.List;

/** One EPP result element, including optional extended validation errors. */
public record EppResult(int code, String message, List<EppExtendedError> extendedErrors) {
    public EppResult {
        extendedErrors = List.copyOf(extendedErrors);
    }
}
