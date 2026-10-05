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
import kz.newt.eppclient.xml.GreetingParser;
import kz.newt.eppclient.xml.SessionXml;
import kz.newt.eppclient.xml.XmlRedactor;

/** One stateful blocking EPP session. Instances are intentionally not thread-safe. */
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

    public ProfileSelectionReport selectionReport() {
        return selectionReport;
    }

    public EppCommandFactory commands() {
        return profile.commands();
    }

    public EppReply<Void> login() throws IOException {
        requireState(State.CONNECTED);
        if (config.login().isBlank() || config.password().isBlank()) {
            throw new IllegalStateException("Login and password are required");
        }
        String request =
                SessionXml.login(
                        config.login(),
                        config.password(),
                        profile.loginObjectUris(greeting),
                        profile.loginExtensionUris(greeting),
                        greeting.languages().contains("en")
                                ? "en"
                                : greeting.languages().stream().sorted().findFirst().orElseThrow());
        EppReply<Void> reply = accept(exchange(request, profile.codec()::unmarshalSession));
        if (reply.result().code() == 1000) state = State.AUTHENTICATED;
        return reply;
    }

    public EppGreeting hello() throws IOException {
        requireOpen();
        return exchange(SessionXml.hello(), GreetingParser::parse);
    }

    public <R> EppReply<R> execute(EppCommand<R> command) throws IOException {
        return execute(command, ignored -> {});
    }

    /**
     * Reports the redacted XML of the actual request before sending it. The observer is called once
     * after validation and marshalling; if it throws, the request is not sent.
     */
    public <R> EppReply<R> execute(EppCommand<R> command, Consumer<String> redactedRequestObserver)
            throws IOException {
        requireState(State.AUTHENTICATED);
        java.util.Objects.requireNonNull(redactedRequestObserver, "redactedRequestObserver");
        validate(command);
        String request = profile.codec().marshal(command, greeting);
        redactedRequestObserver.accept(XmlRedactor.redact(request));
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
        if (command instanceof ContactCreate create) {
            commands().contactRules().validate(create.residenceDetails());
        }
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
        if (reply.result().endsSession()) close();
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
