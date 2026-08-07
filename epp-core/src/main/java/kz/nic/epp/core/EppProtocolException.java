package kz.nic.epp.core;

import java.io.IOException;

public class EppProtocolException extends IOException {
    public EppProtocolException(String message) {
        super(message);
    }
}
