package kz.kaznic.eppclient;

import java.io.IOException;
import java.util.function.Consumer;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.internal.EppTransport;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.profile.ProfileSelectionReport;
import kz.kaznic.eppclient.xml.EppObjectUris;
import kz.kaznic.eppclient.xml.GreetingParser;
import kz.kaznic.eppclient.xml.RawResponseXml;
import kz.kaznic.eppclient.xml.SessionXml;
import kz.kaznic.eppclient.xml.XmlRedactor;
import org.w3c.dom.Element;

/**
 * Facade over transport, profile strategy and XML codecs for one blocking EPP session. Instances
 * are intentionally not thread-safe.
 */
public final class EppClient implements AutoCloseable {
    /** Lifecycle state of this sequential EPP session. */
    public enum State {
        /** Transport is open and login has not succeeded. */
        CONNECTED,
        /** Login succeeded; object commands and logout are permitted. */
        AUTHENTICATED,
        /** Session is terminal and cannot be reused. */
        CLOSED
    }

    /** Largest UTF-8 request XML that fits into one RFC 5734 frame. */
    public static final int MAX_REQUEST_XML_BYTES = EppTransport.MAX_PAYLOAD_LENGTH;

    private final EppClientConfig config;
    private final EppTransport transport;
    private final EppGreeting greeting;
    private final Profile profile;
    private final ProfileSelectionReport selectionReport;
    private volatile State state = State.CONNECTED;

    EppClient(
            EppClientConfig config,
            EppTransport transport,
            EppGreeting greeting,
            Profile profile,
            ProfileSelectionReport selectionReport) {
        this.config = config;
        this.transport = transport;
        this.greeting = greeting;
        this.profile = profile;
        this.selectionReport = selectionReport;
    }

    /**
     * Returns the current lifecycle state.
     *
     * @return current state; reading it does not make command execution thread-safe
     */
    public State state() {
        return state;
    }

    /**
     * Returns the greeting captured when the session was opened.
     *
     * @return original greeting; hello() does not replace this snapshot
     */
    public EppGreeting greeting() {
        return greeting;
    }

    /**
     * Returns the profile selected when opening this session.
     *
     * @return selected profile; its {@link Profile#version()} identifies it
     */
    public Profile profile() {
        return profile;
    }

    /**
     * Returns the version of the selected profile, a shortcut for {@code profile().version()}.
     *
     * @return profile version such as v1
     */
    public String profileVersion() {
        return profile.version();
    }

    /**
     * Returns the EPP protocol version declared by the selected profile.
     *
     * @return protocol version
     */
    public String eppVersion() {
        return profile.eppVersion();
    }

    /**
     * Returns the report produced during profile selection.
     *
     * @return selection report captured when opening the session
     */
    public ProfileSelectionReport selectionReport() {
        return selectionReport;
    }

    /**
     * Provides builders bound to the selected profile.
     *
     * @return profile command factory
     */
    public EppCommandFactory commands() {
        return profile.commands();
    }

    /**
     * Authenticates using the configured credentials without rotating the password.
     *
     * @return registry reply; an ordinary refusal is returned as data
     * @throws IllegalStateException if the session is not CONNECTED or credentials are absent
     * @throws IOException if transport or response decoding fails; the session is closed
     */
    public EppReply<Void> login() throws IOException {
        return login(null);
    }

    /**
     * Authenticates as in RFC 5730 2.9.1.1; {@code null} keeps the password, otherwise {@code
     * newPassword} is sent as {@code <newPW>}. After success the caller must use the new password
     * for future sessions.
     *
     * @param newPassword replacement password, or null to retain the current password
     * @return registry reply, including ordinary authentication refusals
     * @throws IllegalArgumentException if the new password is invalid
     * @throws IllegalStateException if the session is not CONNECTED or login configuration is
     *     invalid
     * @throws IOException if transport or decoding fails; the session is closed
     */
    public EppReply<Void> login(String newPassword) throws IOException {
        return loginWithWire(newPassword).reply();
    }

    /**
     * Authenticates without password rotation and retains the exact wire exchange.
     *
     * @return reply and raw XML containing credentials; keep it out of logs and persistent storage
     * @throws IllegalStateException if the session is not CONNECTED or login configuration is
     *     invalid
     * @throws IOException if transport or decoding fails; the session is closed
     */
    public EppWireExchange<Void> loginWithWire() throws IOException {
        return loginWithWire(null);
    }

    /**
     * Authenticates and optionally rotates the password. Result code 1000 authenticates the
     * session.
     *
     * @param newPassword replacement password, or null to retain the current password
     * @return registry reply and raw XML containing credentials; do not persist this exchange
     * @throws IllegalArgumentException if the new password is invalid
     * @throws IllegalStateException if the session is not CONNECTED or login configuration is
     *     invalid
     * @throws EppWireDecodeException if the reply cannot be decoded; its request XML has both
     *     passwords masked, and the session is closed
     * @throws IOException if transport or decoding fails; the session is closed
     */
    public EppWireExchange<Void> loginWithWire(String newPassword) throws IOException {
        requireState(State.CONNECTED);
        if (newPassword != null) validateNewPassword(newPassword, config.password());
        String request = loginRequest(newPassword);
        EppWireExchange<Void> exchange;
        try {
            exchange = sessionExchangeWithWire(request);
        } catch (EppWireDecodeException exception) {
            // Callers may display the failed request: mask the current and new passwords.
            EppWireDecodeException redacted = exception.withRedactedRequest();
            // Whether the server authenticated this session is unknown; force a fresh login.
            closeAfterFailure(redacted);
            throw redacted;
        }
        accept(exchange.reply());
        if (exchange.reply().result().code() == 1000) state = State.AUTHENTICATED;
        return exchange;
    }

    /**
     * Renders redacted login XML for a prospective password change without sending it.
     *
     * @param newPassword replacement password to validate
     * @return redacted login XML containing a masked newPW element
     * @throws IllegalArgumentException if the new password is invalid
     * @throws IllegalStateException if the session is closed or login configuration is invalid
     */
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

    /**
     * Renders the hello XML used by this profile without sending it.
     *
     * @return hello request XML
     */
    public String helloRequestXml() {
        return profile.helloRequest();
    }

    /**
     * Requests a fresh greeting without replacing the original session capabilities.
     *
     * @return greeting received for this hello exchange
     * @throws IllegalStateException if the session is closed
     * @throws IOException if transport fails (the session is closed) or the greeting cannot be
     *     decoded (the session stays open)
     */
    public EppGreeting hello() throws IOException {
        return helloWithWire().greeting();
    }

    /**
     * Requests a fresh greeting and retains the exact XML without replacing the original greeting.
     *
     * @return hello exchange and parsed greeting
     * @throws IllegalStateException if the session is closed
     * @throws IOException if transport fails (the session is closed) or the greeting cannot be
     *     decoded (the session stays open)
     */
    public EppWireGreeting helloWithWire() throws IOException {
        requireOpen();
        String request = profile.helloRequest();
        return exchangeWithWire(
                request,
                response -> new EppWireGreeting(request, response, GreetingParser.parse(response)));
    }

    /**
     * Validates password rotation before the application replaces its current session.
     *
     * @param newPassword nonblank replacement password of 6..16 characters
     * @param currentPassword current password used to reject an unchanged value
     * @throws IllegalArgumentException if the replacement is invalid or unchanged
     */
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

    /**
     * Validates, encodes and sends a typed command. Mutating commands are never retried: after a
     * transport failure the outcome on the server is unknown.
     *
     * @param <R> typed response data of the command
     * @param command command bound to this session's profile
     * @return registry reply; an ordinary refusal is returned as data, not thrown
     * @throws IllegalArgumentException if the command belongs to another profile or is invalid
     * @throws UnsupportedOperationException if the profile does not support the operation
     * @throws IllegalStateException if the session is not AUTHENTICATED or the server does not
     *     advertise the object namespace
     * @throws IOException if transport fails (the session is closed) or the response cannot be
     *     decoded (the session stays open unless the response ends it)
     */
    public <R> EppReply<R> execute(EppCommand<R> command) throws IOException {
        return executeInternal(command, null);
    }

    /**
     * Prepares a typed command once for display before sending. The resulting XML includes the
     * transaction ID and is the exact request later sent by {@link #executePrepared}.
     *
     * @param <R> typed response data of the command
     * @param command command bound to this session's profile
     * @return request owned by this client that can be sent once
     * @throws EppClientException if the command cannot be encoded
     * @throws IllegalArgumentException if the command belongs to another profile or is invalid
     * @throws IllegalStateException if the session is not AUTHENTICATED
     */
    public <R> EppPreparedRequest<R> prepare(EppCommand<R> command) throws EppClientException {
        requireState(State.AUTHENTICATED);
        validate(command);
        return new EppPreparedRequest<>(this, command, profile.codec().marshal(command, greeting));
    }

    /**
     * Sends a prepared request once and returns the full unredacted wire exchange.
     *
     * @param <R> typed response data of the prepared command
     * @param prepared request created by {@link #prepare} on this client and not yet sent
     * @return exact request and response XML with the decoded reply; keep it out of logs
     * @throws IllegalStateException if the session is not AUTHENTICATED or the request was already
     *     sent
     * @throws IllegalArgumentException if the request was prepared by another client
     * @throws NullPointerException if prepared is null
     * @throws EppWireDecodeException if the response arrived but cannot be decoded; the session
     *     stays open unless the response ends it
     * @throws IOException if transport fails; the session is closed
     */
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
     * Sends an explicitly submitted EPP command envelope unchanged. The caller is responsible for
     * confirming the action with the user and keeping the unredacted XML out of logs and storage.
     * The generic reply contains the EPP result codes; object data remains in responseXml().
     *
     * @param request complete EPP document with one command
     * @return exact request and response XML with the session-level reply
     * @throws IllegalArgumentException if the XML is not a single safe EPP command
     * @throws IllegalStateException if the session is not AUTHENTICATED
     * @throws EppWireDecodeException if the response arrived but cannot be decoded; the session
     *     stays open unless the response ends it
     * @throws IOException if transport fails; the session is closed
     */
    public EppWireExchange<Void> executeRawXml(String request) throws IOException {
        requireState(State.AUTHENTICATED);
        RawCommandXml.validate(request);
        EppWireExchange<Void> result = sessionExchangeWithWire(request);
        accept(result.reply());
        return result;
    }

    /**
     * Sends XML unchanged and decodes its response with a matching typed command. The caller must
     * derive the command from the submitted XML, never from a separate form draft.
     *
     * @param <R> typed response data of the matching command
     * @param request complete EPP document with one command
     * @param responseType command of the same operation, used only to decode the response
     * @return exact request and response XML with the typed reply
     * @throws IllegalArgumentException if the XML is unsafe or does not match responseType
     * @throws IllegalStateException if the session is not AUTHENTICATED
     * @throws EppWireDecodeException if the response arrived but cannot be decoded; the session
     *     stays open unless the response ends it
     * @throws IOException if transport fails; the session is closed
     */
    public <R> EppWireExchange<R> executeRawXml(String request, EppCommand<R> responseType)
            throws IOException {
        requireState(State.AUTHENTICATED);
        Element operation = RawCommandXml.validate(request);
        validate(responseType);
        RawCommandXml.requireResponseType(operation, responseType);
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

    /**
     * Validates, encodes and sends a typed command, first passing its redacted XML to an observer.
     * The observer is called once after validation and marshalling; if it throws, the request is
     * not sent.
     *
     * @param <R> typed response data of the command
     * @param command command bound to this session's profile
     * @param redactedRequestObserver non-null receiver of the redacted request XML
     * @return registry reply; an ordinary refusal is returned as data, not thrown
     * @throws NullPointerException if redactedRequestObserver is null
     * @throws IllegalArgumentException if the command belongs to another profile or is invalid
     * @throws IllegalStateException if the session is not AUTHENTICATED
     * @throws IOException if transport fails (the session is closed) or the response cannot be
     *     decoded (the session stays open unless the response ends it)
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

    /**
     * Renders a redacted sample of the request without sending it; execute generates its own
     * transaction ID for each exchange.
     *
     * @param command command bound to this session's profile
     * @return redacted request XML; nothing is sent
     * @throws EppClientException if the command cannot be encoded
     * @throws IllegalArgumentException if the command belongs to another profile or is invalid
     * @throws IllegalStateException if the session is closed
     */
    public String preview(EppCommand<?> command) throws EppClientException {
        requireOpen();
        validate(command);
        return XmlRedactor.redact(profile.codec().marshal(command, greeting));
    }

    private void validate(EppCommand<?> command) {
        java.util.Objects.requireNonNull(command, "command");
        if (!profile.version().equals(command.profile().version())) {
            throw new IllegalArgumentException(
                    "Command profile "
                            + command.profile().version()
                            + " does not match session "
                            + profile.version());
        }
        if (!commands().supportedOperations().contains(command.operation())) {
            throw new UnsupportedOperationException(
                    "Profile " + profile.version() + " does not support " + command.operation());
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

    /**
     * Ends the EPP session; the transport is closed afterward even when logout fails.
     *
     * @return registry reply to the logout command
     * @throws IllegalStateException if the session is not AUTHENTICATED
     * @throws IOException if transport or decoding fails
     */
    public EppReply<Void> logout() throws IOException {
        return logoutWithWire().reply();
    }

    /**
     * Logs out and retains the exact request and response XML; the session always closes afterward.
     *
     * @return exact logout exchange with the decoded reply
     * @throws IllegalStateException if the session is not AUTHENTICATED
     * @throws IOException if transport or decoding fails
     */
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

    /**
     * Sends one frame and decodes its answer. A transport failure closes the session: the stream
     * position and the server state are unknown. A decode failure does not, because the frame was
     * read completely and the connection is still in step; only a response whose raw result code
     * ends the session (1500, 25xx) closes it.
     */
    private <T> T exchange(String request, ResponseReader<T> reader) throws IOException {
        String response;
        try {
            response = transport.exchange(request);
        } catch (IOException exception) {
            closeAfterFailure(exception);
            throw exception;
        } catch (RuntimeException exception) {
            IOException failure = new IOException("EPP transport failed", exception);
            closeAfterFailure(failure);
            throw failure;
        }
        try {
            return reader.read(response);
        } catch (IOException exception) {
            closeIfSessionEnded(response, exception);
            throw exception;
        } catch (RuntimeException exception) {
            EppClientException failure =
                    new EppClientException("Cannot decode EPP response", exception);
            closeIfSessionEnded(response, failure);
            throw failure;
        }
    }

    /** Closes after an undecodable response only when its raw result code ends the session. */
    private void closeIfSessionEnded(String response, IOException failure) {
        boolean ended =
                RawResponseXml.resultCodes(response).stream()
                        .anyMatch(code -> new EppResult(code, "").endsSession());
        if (ended) closeAfterFailure(failure);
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

    /**
     * Closes the transport without sending logout. Repeated calls have no effect; use {@link
     * #logout()} first to end an authenticated session cleanly.
     *
     * @throws IOException if closing the socket fails
     */
    @Override
    public void close() throws IOException {
        if (state == State.CLOSED) return;
        state = State.CLOSED;
        transport.close();
    }
}
