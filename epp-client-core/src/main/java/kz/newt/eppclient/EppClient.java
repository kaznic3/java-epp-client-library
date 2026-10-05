package kz.newt.eppclient;

import java.io.IOException;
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
                        profile.loginExtensionUris(greeting));
        EppReply<Void> reply = profile.codec().unmarshalSession(exchange(request));
        if (reply.isSuccess()) state = State.AUTHENTICATED;
        return reply;
    }

    public EppGreeting hello() throws IOException {
        requireOpen();
        return GreetingParser.parse(exchange(SessionXml.hello()));
    }

    public <R> EppReply<R> execute(EppCommand<R> command) throws IOException {
        requireState(State.AUTHENTICATED);
        if (!profile.id().equals(command.profileId())) {
            throw new IllegalArgumentException(
                    "Command profile "
                            + command.profileId()
                            + " does not match session "
                            + profile.id());
        }
        String request = profile.codec().marshal(command, greeting);
        return profile.codec().unmarshal(exchange(request), command, greeting);
    }

    public String preview(EppCommand<?> command) throws EppClientException {
        requireOpen();
        if (!profile.id().equals(command.profileId())) {
            throw new IllegalArgumentException(
                    "Command profile "
                            + command.profileId()
                            + " does not match session "
                            + profile.id());
        }
        return XmlRedactor.redact(profile.codec().marshal(command, greeting));
    }

    public EppReply<Void> logout() throws IOException {
        requireState(State.AUTHENTICATED);
        try {
            return profile.codec().unmarshalSession(exchange(SessionXml.logout()));
        } finally {
            close();
        }
    }

    private String exchange(String request) throws IOException {
        try {
            return transport.exchange(request);
        } catch (IOException exception) {
            state = State.CLOSED;
            try {
                transport.close();
            } catch (IOException ignored) {
                // Preserve the exchange failure.
            }
            throw exception;
        }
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
