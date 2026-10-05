package kz.newt.eppclient;

/** One primary EPP result code and its server text. */
public record EppResult(int code, String message) {
    public EppResult {
        message = message == null ? "" : message;
    }

    public boolean success() {
        return code >= 1000 && code < 2000;
    }
}
