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
import kz.newt.eppclient.xml.GreetingParser;
import kz.newt.eppclient.xml.SessionXml;
import kz.newt.eppclient.xml.XmlRedactor;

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

    private final EppClientConfig config;
    private final EppTransport transport;
    private final EppGreeting greeting;
    private final EppProfile profile;
    private final ProfileSelectionReport selectionReport;
    private State state = State.CONNECTED;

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
        requireState(State.CONNECTED);
        if (config.login().isBlank() || config.password().isBlank()) {
            throw new IllegalStateException("Login and password are required");
        }
        if (newPassword != null) validateNewPassword(newPassword, config.password());
        var objectUris =
                profile.loginObjectUris(greeting).stream()
                        .filter(greeting.objectUris()::contains)
                        .distinct()
                        .toList();
        if (objectUris.isEmpty()) {
            throw new IllegalStateException(
                    "Selected profile has no object URIs supported by the server");
        }
        String request =
                SessionXml.login(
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
        EppReply<Void> reply = accept(exchange(request, profile.codec()::unmarshalSession));
        if (reply.result().code() == 1000) state = State.AUTHENTICATED;
        return reply;
    }

    public EppGreeting hello() throws IOException {
        requireOpen();
        return exchange(profile.helloRequest(), GreetingParser::parse);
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
        requireState(State.AUTHENTICATED);
        try {
            return accept(exchange(SessionXml.logout(), profile.codec()::unmarshalSession));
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
