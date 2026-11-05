package kz.newt.eppclient.internal;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.security.KeyStore;
import javax.net.ssl.KeyManager;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import kz.newt.eppclient.EppClientConfig;

/** RFC 5734 length-prefixed blocking transport. */
public final class EppTransport implements AutoCloseable {
    /** Largest UTF-8 XML request accepted by {@link #exchange}. */
    public static final int MAX_PAYLOAD_LENGTH = EppFrameChannel.MAX_PAYLOAD_LENGTH;

    private final Socket socket;
    private final EppFrameChannel frames;

    private EppTransport(Socket socket) throws IOException {
        this.socket = socket;
        frames =
                new EppFrameChannel(
                        new BufferedInputStream(socket.getInputStream()),
                        new BufferedOutputStream(socket.getOutputStream()));
    }

    /**
     * Connects, completes TLS when configured, and reads the greeting frame.
     *
     * @param config connection settings including timeouts and TLS stores
     * @return open transport with the greeting XML
     * @throws IOException if connecting, the TLS handshake or reading the greeting fails; the
     *     socket is closed
     */
    public static Opened open(EppClientConfig config) throws IOException {
        Socket raw = new Socket();
        try {
            raw.connect(
                    new InetSocketAddress(config.host(), config.port()),
                    Math.toIntExact(config.connectTimeout().toMillis()));
            raw.setSoTimeout(Math.toIntExact(config.readTimeout().toMillis()));
            Socket connected = config.tls() ? tls(raw, config) : raw;
            EppTransport transport = new EppTransport(connected);
            return new Opened(transport, transport.frames.read());
        } catch (IOException | RuntimeException exception) {
            try {
                raw.close();
            } catch (IOException ignored) {
                // Preserve the original connection failure.
            }
            throw exception;
        }
    }

    /**
     * Sends one RFC 5734 frame and reads the next frame as the response.
     *
     * @param xml UTF-8 request of at most {@link #MAX_PAYLOAD_LENGTH} bytes
     * @return response XML
     * @throws IOException if writing or reading fails, the read times out, or a frame is invalid
     */
    public String exchange(String xml) throws IOException {
        return frames.exchange(xml);
    }

    private static Socket tls(Socket raw, EppClientConfig config) throws IOException {
        try {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagers(config.tlsConfig()), trustManagers(config.tlsConfig()), null);
            SSLSocket socket =
                    (SSLSocket)
                            context.getSocketFactory()
                                    .createSocket(raw, config.host(), config.port(), true);
            SSLParameters parameters = socket.getSSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            socket.setSSLParameters(parameters);
            socket.setSoTimeout(Math.toIntExact(config.readTimeout().toMillis()));
            socket.startHandshake();
            return socket;
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("Cannot initialize TLS", exception);
        }
    }

    private static KeyManager[] keyManagers(EppClientConfig.TlsConfig config) throws Exception {
        if (config.keyStore() == null) return null;
        KeyStore store = KeyStore.getInstance(config.keyStoreType());
        char[] password = config.keyStorePassword().toCharArray();
        try {
            try (var input = Files.newInputStream(config.keyStore())) {
                store.load(input, password);
            }
            KeyManagerFactory factory =
                    KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            factory.init(store, password);
            return factory.getKeyManagers();
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }

    private static TrustManager[] trustManagers(EppClientConfig.TlsConfig config) throws Exception {
        if (config.trustStore() == null) return null;
        KeyStore store = KeyStore.getInstance(config.trustStoreType());
        char[] password = config.trustStorePassword().toCharArray();
        try {
            try (var input = Files.newInputStream(config.trustStore())) {
                store.load(input, password);
            }
            TrustManagerFactory factory =
                    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init(store);
            return factory.getTrustManagers();
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    /**
     * A connected transport together with the greeting the server sent on connect.
     *
     * @param transport open TLS connection to the EPP server
     * @param greetingXml greeting frame exactly as received
     */
    public record Opened(EppTransport transport, String greetingXml) {}
}
