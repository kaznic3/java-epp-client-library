package kz.nic.epp.core;

import java.io.IOException;

public class EppFrameException extends IOException {
    public EppFrameException(String message) {
        super(message);
    }
}
