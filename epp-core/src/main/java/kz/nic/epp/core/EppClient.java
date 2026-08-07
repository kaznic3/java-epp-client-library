package kz.nic.epp.core;

import kz.nic.epp.xml.EppMessage;
import kz.nic.epp.xml.EppXmlException;
import kz.nic.epp.xml.EppXmlParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class EppClient implements AutoCloseable {
    private final EppConnectionOptions options;
    private final EppTransport transport;
    private final EppXmlParser parser;
    private EppMessage greeting;

    private EppClient(EppConnectionOptions options) {
        this.options = Objects.requireNonNull(options, "options");
        this.transport = new SocketEppTransport(options);
        this.parser = new EppXmlParser();
    }

    public static EppClient connect(EppConnectionOptions options)
            throws IOException, EppXmlException, EppProtocolException {
        EppClient client = new EppClient(options);
        try {
            client.transport.open();
            client.greeting = client.parse(client.transport.receive());
            if (!client.greeting.isGreeting()) {
                throw new EppProtocolException("EPP server did not return a greeting");
            }
            return client;
        } catch (IOException | EppXmlException e) {
            try {
                client.close();
            } catch (IOException closeException) {
                e.addSuppressed(closeException);
            }
            throw e;
        }
    }

    public EppMessage greeting() {
        if (greeting == null) {
            throw new IllegalStateException("EPP client is not connected");
        }
        return greeting;
    }

    public synchronized EppMessage send(String xml)
            throws IOException, EppXmlException {
        Objects.requireNonNull(xml, "xml");
        transport.send(xml.getBytes(StandardCharsets.UTF_8));
        EppMessage response = parse(transport.receive());
        if (!response.isResponse()) {
            throw new EppProtocolException("EPP command did not return a response");
        }
        return response;
    }

    public boolean isOpen() {
        return transport.isOpen();
    }

    public EppConnectionOptions options() {
        return options;
    }

    @Override
    public void close() throws IOException {
        transport.close();
    }

    private EppMessage parse(byte[] xml) throws EppXmlException {
        return parser.parse(xml);
    }
}
