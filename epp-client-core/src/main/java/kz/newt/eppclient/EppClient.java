package kz.newt.eppclient;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.protocol.EppCodecs;
import kz.newt.eppclient.protocol.EppMessageCodec;
import kz.newt.eppclient.response.EppResponseData;
import kz.newt.eppclient.response.EppResponses;

/** Blocking EPP client. One instance represents one stateful EPP session. */
public final class EppClient implements AutoCloseable {
    private static final int MAX_FRAME_SIZE = 8 * 1024 * 1024;
    private static final long IDLE_HELLO_NANOS = TimeUnit.SECONDS.toNanos(45);

    private final EppSettings settings;
    private final EppSpecification specification;
    private final Socket socket;
    private EppGreeting greeting;
    private EppCapabilities capabilities;
    private final EppMessageCodec codec;
    private boolean loggedIn;
    private long lastNetworkActivityNanos;

    private EppClient(
            EppSettings settings,
            EppSpecification specification,
            Socket socket,
            EppGreeting greeting) {
        this.settings = settings;
        this.specification = specification;
        this.socket = socket;
        this.greeting = greeting;
        codec = EppCodecs.forSpecification(specification);
        capabilities = EppCapabilities.advertised(greeting);
        touchNetworkActivity();
    }

    /** Открывает сессию с последней поддерживаемой спецификацией. */
    public static EppClient connect(EppSettings settings) throws IOException {
        return connect(settings, EppSpecification.latest());
    }

    /**
     * Открывает сессию заданной спецификации. Спецификация выбирает кодек, который формирует кадры
     * сессии hello, login и logout.
     */
    public static EppClient connect(EppSettings settings, EppSpecification specification)
            throws IOException {
        Socket socket = createSocket(settings);
        try {
            socket.connect(new InetSocketAddress(settings.host(), settings.port()), 15_000);
            socket.setSoTimeout(60_000);
            if (socket instanceof SSLSocket tlsSocket) tlsSocket.startHandshake();
            String greetingXml = readFrame(socket);
            EppGreeting greeting = EppCodecs.forSpecification(specification).greeting(greetingXml);
            return new EppClient(settings, specification, socket, greeting);
        } catch (IOException | RuntimeException exception) {
            socket.close();
            if (exception instanceof EppClientException clientException) throw clientException;
            if (exception instanceof IOException io) {
                throw new EppClientException(
                        EppFailureCategory.TRANSPORT,
                        "Cannot establish the EPP transport: " + io.getMessage(),
                        true,
                        io);
            }
            throw new EppClientException(
                    EppFailureCategory.PROTOCOL,
                    "The server did not send a valid EPP greeting",
                    true,
                    exception);
        }
    }

    public EppGreeting greeting() {
        return greeting;
    }

    public String greetingXml() {
        return greeting.xml();
    }

    public boolean isLoggedIn() {
        return loggedIn;
    }

    /** Спецификация, чей кодек использует эта сессия. */
    public EppSpecification specification() {
        return specification;
    }

    public EppCapabilities capabilities() {
        return capabilities;
    }

    public Map<String, String> negotiatedExtensionUris() {
        return capabilities.negotiatedExtensionUris();
    }

    /** Sends core EPP hello and replaces the cached greeting with the returned greeting. */
    public EppGreeting hello() throws IOException {
        try {
            writeFrame(socket, codec.hello());
            greeting = codec.greeting(readFrame(socket));
            capabilities = capabilities.refresh(greeting, loggedIn);
            touchNetworkActivity();
            return greeting;
        } catch (IllegalArgumentException exception) {
            throw new EppClientException(
                    EppFailureCategory.PROTOCOL,
                    "The server returned a malformed EPP greeting",
                    true,
                    exception);
        } catch (EppClientException exception) {
            throw exception;
        } catch (IOException exception) {
            throw transport("EPP hello failed", exception);
        }
    }

    public EppReply<EppResponses.NoData> login() throws IOException {
        return login(settings.login(), settings.password());
    }

    /** Logs in after a connection-only greeting was obtained without credentials. */
    public EppReply<EppResponses.NoData> login(String login, String password) throws IOException {
        if (login == null || login.isBlank()) {
            throw new EppClientException(
                    EppFailureCategory.LOCAL_VALIDATION, "Login is required", false);
        }
        if (password == null || password.isBlank()) {
            throw new EppClientException(
                    EppFailureCategory.LOCAL_VALIDATION, "Login password is required", false);
        }
        if (capabilities.selectedObjectUris().isEmpty()) {
            throw new EppClientException(
                    EppFailureCategory.CAPABILITY,
                    "Server greeting advertises no supported EPP object URI",
                    false);
        }
        EppSettings credentials =
                new EppSettings(
                        settings.host(),
                        settings.port(),
                        settings.tls(),
                        login,
                        password,
                        settings.tlsSettings());
        EppReply<EppResponses.NoData> reply =
                sendSession(
                        codec.login(
                                credentials,
                                capabilities.selectedObjectUris(),
                                List.copyOf(capabilities.selectedExtensionUris().values())));
        loggedIn = reply.isSuccess();
        if (loggedIn) capabilities = capabilities.loginNegotiated();
        return reply;
    }

    public <R extends EppResponseData> EppReply<R> execute(EppCommand<R> command)
            throws IOException {
        requireLogin();
        helloWhenIdle();
        String xml = commandXml(command);
        String responseXml = null;
        try {
            writeFrame(socket, xml);
            responseXml = readFrame(socket);
            EppReply<R> reply =
                    codec.unmarshal(responseXml, command, capabilities.namespaces(true));
            touchNetworkActivity();
            return reply;
        } catch (IllegalArgumentException exception) {
            // Ответ сохраняется: без него причину отказа разбора не увидеть.
            throw new EppClientException(
                    EppFailureCategory.PROTOCOL,
                    "The server returned malformed or incomplete EPP XML",
                    true,
                    exception,
                    responseXml == null ? null : EppXml.redactSecrets(responseXml));
        } catch (IOException exception) {
            if (exception instanceof EppClientException clientException) throw clientException;
            throw transport("EPP command transport failed", exception);
        }
    }

    /** Returns the exact negotiated command XML with secrets redacted, without sending it. */
    public String preview(EppCommand<?> command) throws IOException {
        if (loggedIn) return EppXml.redactSecrets(commandXml(command));
        EppCapabilities.Decision decision = capabilities.decision(command, false);
        if (!decision.available()) {
            throw new EppClientException(decision.category(), decision.message(), false);
        }
        return EppXml.redactSecrets(codec.marshal(command, capabilities.namespaces(false)));
    }

    /** Returns canonical redacted XML when no server session exists yet. */
    public static String previewCanonical(EppCommand<?> command) {
        return EppXml.redactSecrets(
                EppCodecs.forCommand(command).marshal(command, EppNamespaces.canonical()));
    }

    private String commandXml(EppCommand<?> command) throws IOException {
        EppCapabilities.Decision decision = capabilities.decision(command, true);
        if (!decision.available()) {
            throw new EppClientException(decision.category(), decision.message(), false);
        }
        return codec.marshal(command, capabilities.namespaces(true));
    }

    public EppReply<EppResponses.NoData> logout() throws IOException {
        requireLogin();
        try {
            return sendSession(codec.logout());
        } finally {
            loggedIn = false;
            close();
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    private EppReply<EppResponses.NoData> sendSession(String xml) throws IOException {
        try {
            writeFrame(socket, xml);
            EppReply<EppResponses.NoData> reply =
                    codec.unmarshal(readFrame(socket), null, capabilities.namespaces(false));
            touchNetworkActivity();
            return reply;
        } catch (IllegalArgumentException exception) {
            throw new EppClientException(
                    EppFailureCategory.PROTOCOL,
                    "The server returned malformed EPP session XML",
                    true,
                    exception);
        } catch (IOException exception) {
            if (exception instanceof EppClientException clientException) throw clientException;
            throw transport("EPP session transport failed", exception);
        }
    }

    private void requireLogin() throws IOException {
        if (!loggedIn) {
            throw new EppClientException(
                    EppFailureCategory.STATE, "Run login before an EPP command", false);
        }
    }

    /**
     * Best-effort idle keep-alive: some registries reject the optional {@code hello} command
     * instead of answering with a greeting. A failed idle ping must not block the command that
     * triggered it.
     */
    private void helloWhenIdle() {
        if (System.nanoTime() - lastNetworkActivityNanos < IDLE_HELLO_NANOS) return;
        try {
            hello();
        } catch (IOException ignored) {
            // Ignored: the triggering command below still exercises the transport
            // and will surface a real transport failure on its own.
        }
    }

    private void touchNetworkActivity() {
        lastNetworkActivityNanos = System.nanoTime();
    }

    private static EppClientException transport(String message, IOException cause) {
        return new EppClientException(
                EppFailureCategory.TRANSPORT, message + ": " + describe(cause), true, cause);
    }

    /** EOF не несёт сообщения, поэтому «null» заменяется описанием разрыва. */
    private static String describe(IOException cause) {
        if (cause instanceof EOFException) {
            return "the server closed the connection without sending a response";
        }
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }

    private static Socket createSocket(EppSettings settings) throws IOException {
        if (!settings.tls()) return new Socket();
        try {
            SSLSocket socket =
                    (SSLSocket)
                            sslContext(settings.tlsSettings()).getSocketFactory().createSocket();
            var parameters = socket.getSSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            socket.setSSLParameters(parameters);
            return socket;
        } catch (Exception exception) {
            throw new IOException("Cannot create TLS socket", exception);
        }
    }

    private static SSLContext sslContext(EppTlsSettings settings) throws Exception {
        if (settings == null || settings.usesJvmDefaults()) return SSLContext.getDefault();
        KeyManagerFactory keyManagers = null;
        if (settings.keyStore() != null) {
            KeyStore keyStore =
                    loadStore(
                            settings.keyStore(),
                            settings.keyStoreType(),
                            settings.keyStorePassword());
            keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keyStore, settings.keyStorePassword().toCharArray());
        }
        TrustManagerFactory trustManagers = null;
        if (settings.trustStore() != null) {
            KeyStore trustStore =
                    loadStore(
                            settings.trustStore(),
                            settings.trustStoreType(),
                            settings.trustStorePassword());
            trustManagers =
                    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(trustStore);
        }
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(
                keyManagers == null ? null : keyManagers.getKeyManagers(),
                trustManagers == null ? null : trustManagers.getTrustManagers(),
                null);
        return context;
    }

    private static KeyStore loadStore(java.nio.file.Path path, String type, String password)
            throws Exception {
        KeyStore store = KeyStore.getInstance(type);
        try (InputStream input = Files.newInputStream(path)) {
            store.load(input, password.toCharArray());
        }
        return store;
    }

    static void writeFrame(Socket socket, String xml) throws IOException {
        byte[] bytes = xml.getBytes(StandardCharsets.UTF_8);
        if (bytes.length + Integer.BYTES > MAX_FRAME_SIZE)
            throw new IOException("EPP XML is larger than the allowed frame size");
        DataOutputStream output = new DataOutputStream(socket.getOutputStream());
        output.writeInt(bytes.length + Integer.BYTES);
        output.write(bytes);
        output.flush();
    }

    static String readFrame(Socket socket) throws IOException {
        DataInputStream input = new DataInputStream(socket.getInputStream());
        int length = input.readInt();
        if (length < Integer.BYTES || length > MAX_FRAME_SIZE)
            throw new IOException("Invalid EPP frame length: " + length);
        byte[] bytes = input.readNBytes(length - Integer.BYTES);
        if (bytes.length != length - Integer.BYTES)
            throw new IOException(
                    "EPP server closed the connection before the full response arrived");
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
