package kz.nic.epp.core;

public class EppException extends Exception {
    public EppException(String message) {
        super(message);
    }

    public EppException(String message, Throwable cause) {
        super(message, cause);
    }
}
