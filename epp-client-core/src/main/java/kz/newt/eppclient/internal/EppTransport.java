package kz.newt.eppclient.internal;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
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
    private static final int HEADER_LENGTH = 4;
    private static final int MAX_FRAME_LENGTH = 16 * 1024 * 1024;

    private final Socket socket;
    private final DataInputStream input;
    private final DataOutputStream output;

    private EppTransport(Socket socket) throws IOException {
        this.socket = socket;
        input = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }

    public static Opened open(EppClientConfig config) throws IOException {
        Socket raw = new Socket();
        try {
            raw.connect(
                    new InetSocketAddress(config.host(), config.port()),
                    Math.toIntExact(config.connectTimeout().toMillis()));
            raw.setSoTimeout(Math.toIntExact(config.readTimeout().toMillis()));
            Socket connected = config.tls() ? tls(raw, config) : raw;
            EppTransport transport = new EppTransport(connected);
            return new Opened(transport, transport.readFrame());
        } catch (IOException | RuntimeException exception) {
            try {
                raw.close();
            } catch (IOException ignored) {
                // Preserve the original connection failure.
            }
            throw exception;
        }
    }

    public String exchange(String xml) throws IOException {
        byte[] payload = xml.getBytes(StandardCharsets.UTF_8);
        if (payload.length > MAX_FRAME_LENGTH - HEADER_LENGTH)
            throw new IOException("EPP frame is too large");
        output.writeInt(payload.length + HEADER_LENGTH);
        output.write(payload);
        output.flush();
        return readFrame();
    }

    private String readFrame() throws IOException {
        int length = input.readInt();
        if (length < HEADER_LENGTH || length > MAX_FRAME_LENGTH) {
            throw new IOException("Invalid EPP frame length: " + length);
        }
        byte[] payload = input.readNBytes(length - HEADER_LENGTH);
        if (payload.length != length - HEADER_LENGTH) throw new IOException("Truncated EPP frame");
        return new String(payload, StandardCharsets.UTF_8);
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
            if (config.tlsConfig().verifyHostname()) {
                parameters.setEndpointIdentificationAlgorithm("HTTPS");
            }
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
        try (var input = Files.newInputStream(config.keyStore())) {
            store.load(input, password);
        }
        KeyManagerFactory factory =
                KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        factory.init(store, password);
        java.util.Arrays.fill(password, '\0');
        return factory.getKeyManagers();
    }

    private static TrustManager[] trustManagers(EppClientConfig.TlsConfig config) throws Exception {
        if (config.trustStore() == null) return null;
        KeyStore store = KeyStore.getInstance(config.trustStoreType());
        char[] password = config.trustStorePassword().toCharArray();
        try (var input = Files.newInputStream(config.trustStore())) {
            store.load(input, password);
        }
        TrustManagerFactory factory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(store);
        java.util.Arrays.fill(password, '\0');
        return factory.getTrustManagers();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    public record Opened(EppTransport transport, String greetingXml) {}
}
