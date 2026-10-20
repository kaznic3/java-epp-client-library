package kz.newt.eppclient;

import java.io.IOException;
import java.util.function.Consumer;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.internal.EppTransport;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.profile.ProfileSelectionReport;
import kz.newt.eppclient.xml.EppObjectUris;
import kz.newt.eppclient.xml.EppWire;
import kz.newt.eppclient.xml.GreetingParser;
import kz.newt.eppclient.xml.SecureXml;
import kz.newt.eppclient.xml.SessionXml;
import kz.newt.eppclient.xml.XmlRedactor;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Facade over transport, profile strategy and XML codecs for one blocking EPP session. Instances
 * are intentionally not thread-safe.
 */
public final class EppClient implements AutoCloseable {
    public enum State {
        CONNECTED,
        AUTHENTICATED,
        CLOSED
    }

    /** Largest UTF-8 request XML that fits into one RFC 5734 frame. */
    public static final int MAX_REQUEST_XML_BYTES = EppTransport.MAX_PAYLOAD_LENGTH;

    private final EppClientConfig config;
    private final EppTransport transport;
    private final EppGreeting greeting;
    private final EppProfile profile;
    private final ProfileSelectionReport selectionReport;
    private volatile State state = State.CONNECTED;

    EppClient(
            EppClientConfig config,
            EppTransport transport,
            EppGreeting greeting,
            EppProfile profile,
            ProfileSelectionReport selectionReport) {
        this.config = config;
        this.transport = transport;
        this.greeting = greeting;
        this.profile = profile;
        this.selectionReport = selectionReport;
    }

    public State state() {
        return state;
    }

    public EppGreeting greeting() {
        return greeting;
    }

    public ProfileId profileId() {
        return profile.id();
    }

    public String profileVersion() {
        return profile.versionLabel();
    }

    public String eppVersion() {
        return profile.eppVersion();
    }

    public ProfileSelectionReport selectionReport() {
        return selectionReport;
    }

    public EppCommandFactory commands() {
        return profile.commands();
    }

    public EppReply<Void> login() throws IOException {
        return login(null);
    }

    /**
     * RFC 5730 2.9.1.1 login; {@code null} keeps the password, otherwise {@code newPassword} is
     * sent as {@code <newPW>}. After success the caller must use the new password for future
     * sessions.
     */
    public EppReply<Void> login(String newPassword) throws IOException {
        return loginWithWire(newPassword).reply();
    }

    /** Login with the exact request and response XML for a local connection view. */
    public EppWireExchange<Void> loginWithWire() throws IOException {
        return loginWithWire(null);
    }

    /** Login and optionally change the password, returning the exact wire exchange. */
    public EppWireExchange<Void> loginWithWire(String newPassword) throws IOException {
        requireState(State.CONNECTED);
        if (newPassword != null) validateNewPassword(newPassword, config.password());
        String request = loginRequest(newPassword);
        EppWireExchange<Void> exchange = sessionExchangeWithWire(request);
        accept(exchange.reply());
        if (exchange.reply().result().code() == 1000) state = State.AUTHENTICATED;
        return exchange;
    }

    /** Redacted login XML with newPW, shown before a password change replaces the session. */
    public String passwordChangePreview(String newPassword) {
        requireOpen();
        validateNewPassword(newPassword, config.password());
        return XmlRedactor.redact(loginRequest(newPassword));
    }

    private String loginRequest(String newPassword) {
        if (config.login().isBlank() || config.password().isBlank()) {
            throw new IllegalStateException("Login and password are required");
        }
        var objectUris =
                profile.loginObjectUris(greeting).stream()
                        .filter(greeting.objectUris()::contains)
                        .distinct()
                        .toList();
        if (objectUris.isEmpty()) {
            throw new IllegalStateException(
                    "Selected profile has no object URIs supported by the server");
        }
        return SessionXml.login(
                config.login(),
                config.password(),
                newPassword,
                objectUris,
                profile.loginExtensionUris(greeting).stream()
                        .filter(greeting.extensionUris()::contains)
                        .distinct()
                        .toList(),
                greeting.languages().contains("en")
                        ? "en"
                        : greeting.languages().stream().sorted().findFirst().orElseThrow());
    }

    /** The exact hello XML this profile sends, for showing it before the request. */
    public String helloRequestXml() {
        return profile.helloRequest();
    }

    public EppGreeting hello() throws IOException {
        return helloWithWire().greeting();
    }

    /** Request a fresh server greeting and retain the exact XML for the local session view. */
    public EppWireGreeting helloWithWire() throws IOException {
        requireOpen();
        String request = profile.helloRequest();
        return exchangeWithWire(
                request,
                response -> new EppWireGreeting(request, response, GreetingParser.parse(response)));
    }

    /** Checks a password change before the application closes its existing session. */
    public static void validateNewPassword(String newPassword, String currentPassword) {
        if (newPassword == null
                || newPassword.isBlank()
                || newPassword.length() < 6
                || newPassword.length() > 16)
            throw new IllegalArgumentException(
                    "New password must be 6..16 characters (RFC 5730 pwType)");
        if (newPassword.equals(currentPassword))
            throw new IllegalArgumentException("New password equals the current one");
    }

    public <R> EppReply<R> execute(EppCommand<R> command) throws IOException {
        return executeInternal(command, null);
    }

    /**
     * Prepare a typed command once for display before sending. The resulting XML includes the
     * transaction ID and is the exact request later sent by {@link #executePrepared}.
     */
    public <R> EppPreparedRequest<R> prepare(EppCommand<R> command) throws EppClientException {
        requireState(State.AUTHENTICATED);
        validate(command);
        return new EppPreparedRequest<>(this, command, profile.codec().marshal(command, greeting));
    }

    /** Send a prepared request once and return the full unredacted wire exchange. */
    public <R> EppWireExchange<R> executePrepared(EppPreparedRequest<R> prepared)
            throws IOException {
        requireState(State.AUTHENTICATED);
        java.util.Objects.requireNonNull(prepared, "prepared");
        prepared.claim(this);
        String request = prepared.xml();
        EppWireExchange<R> result =
                exchangeWithWire(
                        request,
                        response ->
                                new EppWireExchange<>(
                                        request,
                                        response,
                                        profile.codec()
                                                .unmarshal(
                                                        response, prepared.command(), greeting)));
        accept(result.reply());
        return result;
    }

    /**
     * Send an explicitly submitted EPP command envelope unchanged. The caller is responsible for
     * confirming the action with the user and keeping the unredacted XML out of logs and storage.
     * The generic reply contains the EPP result codes; object data remains in responseXml().
     */
    public EppWireExchange<Void> executeRawXml(String request) throws IOException {
        requireState(State.AUTHENTICATED);
        validateRawCommand(request);
        EppWireExchange<Void> result = sessionExchangeWithWire(request);
        accept(result.reply());
        return result;
    }

    /**
     * Send XML unchanged and decode its response with a matching typed command. The caller must
     * derive the command from the submitted XML, never from a separate form draft.
     */
    public <R> EppWireExchange<R> executeRawXml(String request, EppCommand<R> responseType)
            throws IOException {
        requireState(State.AUTHENTICATED);
        Element operation = validateRawCommand(request);
        validate(responseType);
        String[] parts = responseType.operation().split(":", 2);
        if (parts.length != 2
                || !EppWire.EPP.equals(operation.getNamespaceURI())
                || !parts[1].equals(operation.getLocalName()))
            throw new IllegalArgumentException("XML operation does not match response type");
        String objectUri = EppObjectUris.forOperation(responseType.operation());
        if (objectUri != null) {
            Element object = null;
            for (Node child = operation.getFirstChild();
                    child != null;
                    child = child.getNextSibling()) {
                if (child instanceof Element element) {
                    if (object != null) throw new IllegalArgumentException("Multiple EPP objects");
                    object = element;
                }
            }
            if (object == null
                    || !objectUri.equals(object.getNamespaceURI())
                    || !parts[1].equals(object.getLocalName()))
                throw new IllegalArgumentException("XML object does not match response type");
        }
        EppWireExchange<R> result =
                exchangeWithWire(
                        request,
                        response ->
                                new EppWireExchange<>(
                                        request,
                                        response,
                                        profile.codec()
                                                .unmarshal(response, responseType, greeting)));
        accept(result.reply());
        return result;
    }

    private EppWireExchange<Void> sessionExchangeWithWire(String request) throws IOException {
        return exchangeWithWire(
                request,
                response ->
                        new EppWireExchange<>(
                                request, response, profile.codec().unmarshalSession(response)));
    }

    /**
     * Exchange whose decode failure keeps both XML documents for the local UI. Transport failures
     * stay plain {@link IOException}s: no response exists for them.
     */
    private <T> T exchangeWithWire(String request, WireDecoder<T> decoder) throws IOException {
        return exchange(
                request,
                response -> {
                    try {
                        return decoder.decode(response);
                    } catch (EppClientException | RuntimeException exception) {
                        throw new EppWireDecodeException(request, response, exception);
                    }
                });
    }

    private static Element validateRawCommand(String request) {
        if (request == null || request.isBlank())
            throw new IllegalArgumentException("EPP XML is required");
        if (request.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                > MAX_REQUEST_XML_BYTES)
            throw new IllegalArgumentException("EPP XML exceeds the frame limit");
        Element root = SecureXml.parse(request).getDocumentElement();
        if (!EppWire.EPP.equals(root.getNamespaceURI()) || !"epp".equals(root.getLocalName()))
            throw new IllegalArgumentException("Expected an EPP envelope");
        Element command = null;
        for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                if (command != null
                        || !EppWire.EPP.equals(element.getNamespaceURI())
                        || !"command".equals(element.getLocalName()))
                    throw new IllegalArgumentException("Expected exactly one EPP command");
                command = element;
            } else if (child.getNodeType() == Node.TEXT_NODE && !child.getTextContent().isBlank()) {
                throw new IllegalArgumentException("Unexpected text in EPP envelope");
            }
        }
        if (command == null) throw new IllegalArgumentException("EPP command is missing");
        Element operation = null;
        for (Node child = command.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                if (EppWire.EPP.equals(element.getNamespaceURI())
                        && ("extension".equals(element.getLocalName())
                                || "clTRID".equals(element.getLocalName()))) continue;
                if (EppWire.EPP.equals(element.getNamespaceURI())
                        && "login".equals(element.getLocalName()))
                    throw new IllegalArgumentException(
                            "Login is managed by the application connection flow");
                if (operation != null)
                    throw new IllegalArgumentException(
                            "Expected exactly one EPP command operation");
                operation = element;
            } else if (child.getNodeType() == Node.TEXT_NODE && !child.getTextContent().isBlank()) {
                throw new IllegalArgumentException("Unexpected text in EPP command");
            }
        }
        if (operation == null)
            throw new IllegalArgumentException("Expected exactly one EPP command operation");
        return operation;
    }

    /**
     * Observer hook reporting the redacted XML of the actual request before sending it. The
     * observer is called once after validation and marshalling; if it throws, the request is not
     * sent.
     */
    public <R> EppReply<R> execute(EppCommand<R> command, Consumer<String> redactedRequestObserver)
            throws IOException {
        java.util.Objects.requireNonNull(redactedRequestObserver, "redactedRequestObserver");
        return executeInternal(command, redactedRequestObserver);
    }

    private <R> EppReply<R> executeInternal(
            EppCommand<R> command, Consumer<String> redactedRequestObserver) throws IOException {
        requireState(State.AUTHENTICATED);
        validate(command);
        String request = profile.codec().marshal(command, greeting);
        if (redactedRequestObserver != null) {
            redactedRequestObserver.accept(XmlRedactor.redact(request));
        }
        return accept(exchange(request, xml -> profile.codec().unmarshal(xml, command, greeting)));
    }

    /** Offline rendering sample; execute generates its own transaction ID for each exchange. */
    public String preview(EppCommand<?> command) throws EppClientException {
        requireOpen();
        validate(command);
        return XmlRedactor.redact(profile.codec().marshal(command, greeting));
    }

    private void validate(EppCommand<?> command) {
        java.util.Objects.requireNonNull(command, "command");
        if (!profile.id().equals(command.profileId())) {
            throw new IllegalArgumentException(
                    "Command profile "
                            + command.profileId()
                            + " does not match session "
                            + profile.id());
        }
        if (!commands().supportedOperations().contains(command.operation())) {
            throw new UnsupportedOperationException(
                    "Profile " + profile.id() + " does not support " + command.operation());
        }
        String objectUri = EppObjectUris.forOperation(command.operation());
        if (objectUri != null && !greeting.objectUris().contains(objectUri)) {
            throw new IllegalStateException(
                    "Server does not advertise " + objectUri + " for " + command.operation());
        }
        if (command instanceof ContactCreate create) {
            commands().contactRules().validate(create.residenceDetails());
        }
        commands().validate(command);
    }

    public EppReply<Void> logout() throws IOException {
        return logoutWithWire().reply();
    }

    /** Logout with the exact request and response XML; the session always closes afterward. */
    public EppWireExchange<Void> logoutWithWire() throws IOException {
        requireState(State.AUTHENTICATED);
        try {
            EppWireExchange<Void> result = sessionExchangeWithWire(SessionXml.logout());
            accept(result.reply());
            return result;
        } finally {
            close();
        }
    }

    private <T> T exchange(String request, ResponseReader<T> reader) throws IOException {
        try {
            return reader.read(transport.exchange(request));
        } catch (IOException exception) {
            closeAfterFailure(exception);
            throw exception;
        } catch (RuntimeException exception) {
            EppClientException failure =
                    new EppClientException("Cannot decode EPP response", exception);
            closeAfterFailure(failure);
            throw failure;
        }
    }

    private <T> EppReply<T> accept(EppReply<T> reply) throws IOException {
        if (reply.endsSession()) close();
        return reply;
    }

    private void closeAfterFailure(IOException failure) {
        try {
            close();
        } catch (IOException closeFailure) {
            failure.addSuppressed(closeFailure);
        }
    }

    @FunctionalInterface
    private interface ResponseReader<T> {
        T read(String xml) throws IOException;
    }

    @FunctionalInterface
    private interface WireDecoder<T> {
        T decode(String xml) throws EppClientException;
    }

    private void requireOpen() {
        if (state == State.CLOSED) throw new IllegalStateException("EPP session is closed");
    }

    private void requireState(State required) {
        if (state != required)
            throw new IllegalStateException("Required state " + required + ", current " + state);
    }

    @Override
    public void close() throws IOException {
        if (state == State.CLOSED) return;
        state = State.CLOSED;
        transport.close();
    }
}
