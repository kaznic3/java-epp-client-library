package kz.nic.epp.core;

import java.io.IOException;

public interface EppTransport extends AutoCloseable {
    void open() throws IOException;

    void send(byte[] xml) throws IOException;

    byte[] receive() throws IOException;

    boolean isOpen();

    @Override
    void close() throws IOException;
}
