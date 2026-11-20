package kz.newt.eppclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.command.ContactRules;
import kz.newt.eppclient.command.DefaultEppCommandFactory;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.command.Poll;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.profile.ProfileMatch;
import kz.newt.eppclient.profile.ProfilePreference;
import kz.newt.eppclient.profile.ProfileRegistry;
import kz.newt.eppclient.profile.ProfileSelector;
import kz.newt.eppclient.response.PollResult;
import kz.newt.eppclient.xml.AbstractEppCodec;
import kz.newt.eppclient.xml.EppCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Session state after undecodable responses, against a scripted RFC 5734 server on the loopback
 * interface.
 */
class EppClientSessionTest {
    private static final ProfileId PROFILE = new ProfileId("test", "1");

    private static final String GREETING =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><greeting>"
                    + "<svID>Loopback test server</svID><svDate>2026-11-20T00:00:00Z</svDate>"
                    + "<svcMenu><version>1.0</version><lang>en</lang>"
                    + "<objURI>urn:ietf:params:xml:ns:domain-1.0</objURI>"
                    + "<objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>"
                    + "</svcMenu></greeting></epp>";

    private static final String LOGIN_OK = response("<result code=\"1000\"><msg>OK</msg></result>");

    /** A poll message whose count is not a number: the strict codec rejects the whole reply. */
    private static final String BROKEN_POLL =
            response(
                    "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                            + "<msgQ count=\"many\" id=\"4242\"><msg>Notice</msg></msgQ>");

    private static final String EMPTY_QUEUE =
            response("<result code=\"1300\"><msg>No messages</msg></result>");

    private final List<Thread> servers = new ArrayList<>();
    private EppClient client;

    @AfterEach
    void closeClient() throws Exception {
        if (client != null) client.close();
        for (Thread server : servers) server.join(5_000);
    }

    @Test
    void undecodableReplyKeepsTheSessionAuthenticated() throws IOException {
        client = connect(LOGIN_OK, BROKEN_POLL, EMPTY_QUEUE);
        client.login();
        assertEquals(EppClient.State.AUTHENTICATED, client.state());
        Poll request = client.commands().poll().request().build();

        IOException failure = assertThrows(IOException.class, () -> client.execute(request));

        assertInstanceOf(EppClientException.class, failure);
        assertEquals(EppClient.State.AUTHENTICATED, client.state());
        EppReply<PollResult> next = client.execute(request);
        assertEquals(1300, next.result().code());
    }

    @Test
    void wireExchangeKeepsBothDocumentsAndTheMessageIdForAck() throws IOException {
        client = connect(LOGIN_OK, BROKEN_POLL);
        client.login();
        EppPreparedRequest<PollResult> prepared =
                client.prepare(client.commands().poll().request().build());

        EppWireDecodeException failure =
                assertThrows(EppWireDecodeException.class, () -> client.executePrepared(prepared));

        assertEquals(prepared.xml(), failure.requestXml());
        assertEquals(BROKEN_POLL, failure.responseXml());
        assertEquals("4242", failure.messageQueue().messageId());
        assertEquals(EppClient.State.AUTHENTICATED, client.state());
    }

    @Test
    void undecodableReplyThatEndsTheSessionClosesIt() throws IOException {
        String closing =
                response(
                        "<result code=\"2500\"><msg>Command failed; server closing</msg></result>"
                                + "<msgQ count=\"many\" id=\"1\"/>");
        client = connect(LOGIN_OK, closing);
        client.login();

        assertThrows(
                IOException.class,
                () -> client.execute(client.commands().poll().request().build()));

        assertEquals(EppClient.State.CLOSED, client.state());
    }

    @Test
    void undecodableLoginReplyClosesTheSession() {
        client = assertDoesConnect(BROKEN_POLL);

        IOException failure = assertThrows(IOException.class, client::login);

        assertInstanceOf(EppWireDecodeException.class, failure);
        assertEquals(EppClient.State.CLOSED, client.state());
    }

    private EppClient assertDoesConnect(String... responses) {
        try {
            return connect(responses);
        } catch (IOException exception) {
            throw new AssertionError("Cannot reach the loopback server", exception);
        }
    }

    static String response(String children) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response>"
                + children
                + "<trID><svTRID>sv-1</svTRID></trID></response></epp>";
    }

    /** Starts a one-connection server that answers each request with the next response. */
    private EppClient connect(String... responses) throws IOException {
        ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread server =
                Thread.ofVirtual()
                        .start(
                                () -> {
                                    try (listener;
                                            Socket socket = listener.accept();
                                            var input =
                                                    new DataInputStream(socket.getInputStream());
                                            var output =
                                                    new DataOutputStream(
                                                            socket.getOutputStream())) {
                                        write(output, GREETING);
                                        for (String reply : responses) {
                                            read(input);
                                            write(output, reply);
                                        }
                                        // Wait for the client to hang up.
                                        while (true) read(input);
                                    } catch (IOException closed) {
                                        // The client closed the connection; the test is over.
                                    }
                                });
        servers.add(server);
        EppClientConfig config =
                EppClientConfig.builder()
                        .host(InetAddress.getLoopbackAddress().getHostAddress())
                        .port(listener.getLocalPort())
                        .tls(false)
                        .allowPlaintextForOte(true)
                        .connectTimeout(Duration.ofSeconds(5))
                        .readTimeout(Duration.ofSeconds(5))
                        .credentials("test-registrar", "test-password-1")
                        .profile(ProfilePreference.pinned(PROFILE))
                        .build();
        return new EppSessionFactory(ProfileRegistry.of(new TestProfile()), new ProfileSelector())
                .open(config);
    }

    private static void write(DataOutputStream output, String xml) throws IOException {
        byte[] payload = xml.getBytes(StandardCharsets.UTF_8);
        output.writeInt(payload.length + Integer.BYTES);
        output.write(payload);
        output.flush();
    }

    private static String read(DataInputStream input) throws IOException {
        int length;
        try {
            length = input.readInt();
        } catch (EOFException closed) {
            throw new IOException("closed", closed);
        }
        byte[] payload = new byte[length - Integer.BYTES];
        input.readFully(payload);
        return new String(payload, StandardCharsets.UTF_8);
    }

    /** Minimal profile over the common RFC codec. */
    private static final class TestProfile implements EppProfile {
        private final EppCodec codec = new AbstractEppCodec(PROFILE) {};
        private final EppCommandFactory commands =
                new DefaultEppCommandFactory(PROFILE, ContactRules.standard());

        @Override
        public ProfileId id() {
            return PROFILE;
        }

        @Override
        public int priority() {
            return 0;
        }

        @Override
        public ProfileMatch match(EppGreeting greeting) {
            return ProfileMatch.success();
        }

        @Override
        public EppCommandFactory commands() {
            return commands;
        }

        @Override
        public EppCodec codec() {
            return codec;
        }
    }
}
