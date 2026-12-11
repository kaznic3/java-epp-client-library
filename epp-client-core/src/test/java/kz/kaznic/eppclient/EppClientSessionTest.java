package kz.kaznic.eppclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import kz.kaznic.eppclient.command.DomainCheck;
import kz.kaznic.eppclient.command.Poll;
import kz.kaznic.eppclient.profile.ProfileRegistry;
import kz.kaznic.eppclient.profile.ProfileSelectionException;
import kz.kaznic.eppclient.profile.ProfileSelector;
import kz.kaznic.eppclient.response.CheckResult;
import kz.kaznic.eppclient.response.PollResult;
import kz.kaznic.eppclient.testing.TestProfile;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.SecureXml;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

/** Session lifecycle against a scripted RFC 5734 server on the loopback interface. */
class EppClientSessionTest {
    private static final String GREETING =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><greeting>"
                    + "<svID>Loopback test server</svID><svDate>2026-11-20T00:00:00Z</svDate>"
                    + "<svcMenu><version>1.0</version><lang>en</lang>"
                    + "<objURI>urn:ietf:params:xml:ns:domain-1.0</objURI>"
                    + "<objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>"
                    + "</svcMenu></greeting></epp>";

    private static String response(String children) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response>"
                + children
                + "<trID><svTRID>sv-1</svTRID></trID></response></epp>";
    }

    private static final String LOGIN_OK = response("<result code=\"1000\"><msg>OK</msg></result>");
    private static final String LOGOUT_OK =
            response("<result code=\"1500\"><msg>Command completed; ending session</msg></result>");
    private static final String AUTH_FAILED =
            response("<result code=\"2200\"><msg>Authentication error</msg></result>");

    /** A poll message whose count is not a number: the strict codec rejects the whole reply. */
    private static final String BROKEN_POLL =
            response(
                    "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                            + "<msgQ count=\"many\" id=\"4242\"><msg>Notice</msg></msgQ>");

    private static final String EMPTY_QUEUE =
            response("<result code=\"1300\"><msg>No messages</msg></result>");

    private static final String CHECK_REPLY =
            response(
                    "<result code=\"1000\"><msg>OK</msg></result>"
                            + "<resData><domain:chkData"
                            + " xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                            + "<domain:cd><domain:name avail=\"1\">example.kz</domain:name>"
                            + "</domain:cd></domain:chkData></resData>");

    private final List<AutoCloseable> resources = new ArrayList<>();
    private final List<Thread> servers = new ArrayList<>();
    private final List<String> received = new CopyOnWriteArrayList<>();

    @AfterEach
    void closeResources() throws Exception {
        for (AutoCloseable resource : resources) resource.close();
        for (Thread server : servers) server.join(5_000);
    }

    private static void write(DataOutputStream output, String xml) throws IOException {
        byte[] payload = xml.getBytes(StandardCharsets.UTF_8);
        output.writeInt(payload.length + 4);
        output.write(payload);
        output.flush();
    }

    private static String read(DataInputStream input) throws IOException {
        byte[] payload = new byte[input.readInt() - 4];
        input.readFully(payload);
        return new String(payload, StandardCharsets.UTF_8);
    }

    /** Starts a one-connection server that sends a greeting and answers in order. */
    private int serve(String greeting, String... responses) throws IOException {
        ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        resources.add(listener);
        servers.add(
                Thread.ofVirtual()
                        .start(
                                () -> {
                                    try (Socket connection = listener.accept()) {
                                        var input =
                                                new DataInputStream(connection.getInputStream());
                                        var output =
                                                new DataOutputStream(connection.getOutputStream());
                                        write(output, greeting);
                                        for (String reply : responses) {
                                            received.add(read(input));
                                            write(output, reply);
                                        }
                                        // Wait for the client to hang up.
                                        while (true) received.add(read(input));
                                    } catch (IOException ignored) {
                                        // the client closed the connection; the test is over
                                    }
                                }));
        return listener.getLocalPort();
    }

    private static EppClientConfig.Builder config(int port) {
        return EppClientConfig.builder()
                .host("127.0.0.1")
                .port(port)
                .tls(false)
                .allowPlaintextForOte(true)
                .connectTimeout(Duration.ofSeconds(5))
                .readTimeout(Duration.ofSeconds(5))
                .credentials("test-registrar", "test-password-1")
                .profile(TestProfile.DEFAULT);
    }

    private static EppSessionFactory factory() {
        return new EppSessionFactory(
                ProfileRegistry.of(TestProfile.DEFAULT), new ProfileSelector());
    }

    private EppClient connect(String... responses) throws IOException {
        EppClient client = factory().open(config(serve(GREETING, responses)).build());
        resources.add(client);
        return client;
    }

    private static Poll pollRequest(EppClient client) {
        return client.commands().poll().request().build();
    }

    @Test
    void greetingLoginCommandLogout() throws IOException {
        EppClient client = connect(LOGIN_OK, CHECK_REPLY, LOGOUT_OK);

        assertEquals(EppClient.State.CONNECTED, client.state());
        assertEquals("Loopback test server", client.greeting().serverId());
        assertSame(TestProfile.DEFAULT, client.profile());
        assertEquals(TestProfile.VERSION, client.profile().version());
        assertEquals("1", client.profileVersion());
        assertEquals("1.0", client.eppVersion());
        assertEquals(TestProfile.VERSION, client.selectionReport().selected());

        EppReply<Void> login = client.login();
        assertEquals(1000, login.result().code());
        assertEquals(EppClient.State.AUTHENTICATED, client.state());

        DomainCheck check = client.commands().domainCheck().name("example.kz").build();
        List<String> observed = new ArrayList<>();
        EppReply<CheckResult> reply = client.execute(check, observed::add);
        assertTrue(reply.data().items().getFirst().available());
        assertEquals(1, observed.size());

        EppReply<Void> logout = client.logout();
        assertEquals(1500, logout.result().code());
        assertEquals(EppClient.State.CLOSED, client.state());

        Document loginXml = SecureXml.parse(received.get(0));
        assertEquals(
                "test-registrar",
                loginXml.getElementsByTagNameNS(kz.kaznic.eppclient.xml.EppWire.EPP, "clID")
                        .item(0)
                        .getTextContent());
        assertEquals(List.of(ContactWire.CONTACT, DomainWire.DOMAIN), texts(loginXml, "objURI"));
        assertEquals(List.of("en"), texts(loginXml, "lang"));
        assertTrue(received.get(1).contains("example.kz"), received.get(1));
        assertEquals(1, texts(SecureXml.parse(received.get(2)), "logout").size());
    }

    private static List<String> texts(Document document, String name) {
        var nodes = document.getElementsByTagNameNS(kz.kaznic.eppclient.xml.EppWire.EPP, name);
        List<String> values = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) values.add(nodes.item(i).getTextContent());
        return Collections.unmodifiableList(values);
    }

    @Test
    void refusedLoginKeepsTheSessionConnected() throws IOException {
        EppClient client = connect(AUTH_FAILED);

        EppReply<Void> reply = client.login();

        assertEquals(2200, reply.result().code());
        assertFalse(reply.isSuccess());
        assertEquals(EppClient.State.CONNECTED, client.state());
        assertThrows(IllegalStateException.class, () -> client.execute(pollRequest(client)));
    }

    @Test
    void commandsRequireAnAuthenticatedSession() throws IOException {
        EppClient client = connect();

        assertThrows(IllegalStateException.class, () -> client.execute(pollRequest(client)));
        assertThrows(IllegalStateException.class, () -> client.prepare(pollRequest(client)));
        assertThrows(IllegalStateException.class, client::logout);
        assertThrows(
                IllegalStateException.class,
                () -> client.executeRawXml("<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"/>"));
    }

    @Test
    void loginRequiresConfiguredCredentials() throws IOException {
        int port = serve(GREETING);
        EppClient client = factory().open(config(port).credentials("", "").build());
        resources.add(client);

        assertThrows(IllegalStateException.class, client::login);
    }

    @Test
    void undecodableReplyKeepsTheSessionAuthenticated() throws IOException {
        EppClient client = connect(LOGIN_OK, BROKEN_POLL, EMPTY_QUEUE);
        client.login();
        Poll request = pollRequest(client);

        IOException failure = assertThrows(IOException.class, () -> client.execute(request));

        assertInstanceOf(EppClientException.class, failure);
        assertEquals(EppClient.State.AUTHENTICATED, client.state());
        EppReply<PollResult> followUp = client.execute(request);
        assertEquals(1300, followUp.result().code());
    }

    @Test
    void wireExchangeKeepsBothDocumentsAndTheMessageIdForAck() throws IOException {
        EppClient client = connect(LOGIN_OK, BROKEN_POLL);
        client.login();
        EppPreparedRequest<PollResult> prepared = client.prepare(pollRequest(client));

        EppWireDecodeException failure =
                assertThrows(EppWireDecodeException.class, () -> client.executePrepared(prepared));

        assertEquals(prepared.xml(), failure.requestXml());
        assertEquals(BROKEN_POLL, failure.responseXml());
        assertEquals("4242", failure.messageQueue().messageId());
        assertEquals(EppClient.State.AUTHENTICATED, client.state());
    }

    @Test
    void preparedRequestIsSentOnceAndOnlyByItsOwner() throws IOException {
        EppClient client = connect(LOGIN_OK, EMPTY_QUEUE);
        client.login();
        EppPreparedRequest<PollResult> prepared = client.prepare(pollRequest(client));

        assertEquals(
                "EppPreparedRequest[operation=session:poll, xml=<sensitive>]", prepared.toString());
        EppWireExchange<PollResult> exchange = client.executePrepared(prepared);
        assertEquals(1300, exchange.reply().result().code());
        assertEquals(prepared.xml(), received.get(1));
        assertTrue(exchange.toString().contains("<sensitive>"), exchange.toString());
        assertThrows(IllegalStateException.class, () -> client.executePrepared(prepared));

        EppClient other = connect(LOGIN_OK);
        other.login();
        assertThrows(IllegalArgumentException.class, () -> other.executePrepared(prepared));
    }

    @Test
    void undecodableReplyThatEndsTheSessionClosesIt() throws IOException {
        String closing =
                response(
                        "<result code=\"2500\"><msg>Command failed; server closing</msg></result>"
                                + "<msgQ count=\"many\" id=\"1\"/>");
        EppClient client = connect(LOGIN_OK, closing);
        client.login();

        assertThrows(IOException.class, () -> client.execute(pollRequest(client)));

        assertEquals(EppClient.State.CLOSED, client.state());
    }

    @Test
    void decodedSessionEndingReplyClosesTheSession() throws IOException {
        String closing =
                response("<result code=\"2502\"><msg>Session limit exceeded</msg></result>");
        EppClient client = connect(LOGIN_OK, closing);
        client.login();

        EppReply<PollResult> reply = client.execute(pollRequest(client));

        assertTrue(reply.endsSession());
        assertEquals(EppClient.State.CLOSED, client.state());
        assertThrows(IllegalStateException.class, () -> client.preview(pollRequest(client)));
    }

    @Test
    void undecodableLoginReplyClosesTheSession() throws IOException {
        EppClient client = connect(BROKEN_POLL);

        assertThrows(EppWireDecodeException.class, client::login);

        assertEquals(EppClient.State.CLOSED, client.state());
    }

    @Test
    void undecodablePasswordChangeReplyMasksBothPasswords() throws IOException {
        EppClient client = connect(BROKEN_POLL);

        EppWireDecodeException failure =
                assertThrows(
                        EppWireDecodeException.class, () -> client.loginWithWire("new-secret-2"));

        String request = failure.requestXml();
        assertFalse(request.contains("test-password-1"), request);
        assertFalse(request.contains("new-secret-2"), request);
        assertTrue(request.contains("newPW"), request);
        assertTrue(request.contains("***"), request);
        assertTrue(request.contains("test-registrar"), request);
        assertEquals(BROKEN_POLL, failure.responseXml());
        assertTrue(failure.getMessage().startsWith("Cannot decode EPP response"));
        assertEquals(EppClient.State.CLOSED, client.state());
        // The server did receive the real new password.
        assertTrue(received.get(0).contains("new-secret-2"));
    }

    @Test
    void newPasswordIsValidatedBeforeAnythingIsSent() throws IOException {
        EppClient client = connect();

        assertThrows(IllegalArgumentException.class, () -> client.login("short"));
        assertThrows(IllegalArgumentException.class, () -> client.login("x".repeat(17)));
        assertThrows(IllegalArgumentException.class, () -> client.login("test-password-1"));
        assertEquals(EppClient.State.CONNECTED, client.state());

        String preview = client.passwordChangePreview("new-secret-2");
        assertFalse(preview.contains("new-secret-2"), preview);
        assertFalse(preview.contains("test-password-1"), preview);
        assertTrue(received.isEmpty());
    }

    @Test
    void previewRedactsAndSendsNothing() throws IOException {
        EppClient client = connect();
        var create =
                client.commands()
                        .domainCreate()
                        .name("example.kz")
                        .authInfo("create-secret")
                        .build();

        String preview = client.preview(create);

        assertFalse(preview.contains("create-secret"), preview);
        assertTrue(preview.contains("example.kz"), preview);
        assertTrue(received.isEmpty());
    }

    @Test
    void commandsAreCheckedAgainstTheProfileAndTheGreeting() throws IOException {
        EppClient client = connect(LOGIN_OK);
        client.login();

        var foreign = new Poll(TestProfile.of("v2"), false, null);
        IllegalArgumentException mismatch =
                assertThrows(IllegalArgumentException.class, () -> client.execute(foreign));
        assertEquals("Command profile v2 does not match session 1", mismatch.getMessage());
        // The greeting does not advertise host-1.0.
        var host = client.commands().hostInfo().name("ns1.example.kz").build();
        IllegalStateException failure =
                assertThrows(IllegalStateException.class, () -> client.execute(host));
        assertTrue(failure.getMessage().contains("host-1.0"), failure.getMessage());
        assertEquals(EppClient.State.AUTHENTICATED, client.state());
        assertEquals(1, received.size());
    }

    @Test
    void rawXmlIsSentUnchanged() throws IOException {
        EppClient client = connect(LOGIN_OK, CHECK_REPLY);
        client.login();
        String raw =
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command><check>"
                        + "<domain:check xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                        + "<domain:name>example.kz</domain:name></domain:check></check>"
                        + "<clTRID>RAW-1</clTRID></command></epp>";
        DomainCheck type = client.commands().domainCheck().name("example.kz").build();

        EppWireExchange<CheckResult> exchange = client.executeRawXml(raw, type);

        assertEquals(raw, received.get(1));
        assertEquals(CHECK_REPLY, exchange.responseXml());
        assertTrue(exchange.reply().data().items().getFirst().available());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        client.executeRawXml(
                                raw, client.commands().domainInfo().name("example.kz").build()));
    }

    @Test
    void helloReturnsAFreshGreetingAndKeepsTheOriginal() throws IOException {
        String other = GREETING.replace("Loopback test server", "Second greeting");
        EppClient client = connect(other);

        EppWireGreeting hello = client.helloWithWire();

        assertEquals("Second greeting", hello.greeting().serverId());
        assertEquals("Loopback test server", client.greeting().serverId());
        assertEquals(client.helloRequestXml(), hello.requestXml());
        assertEquals(EppClient.State.CONNECTED, client.state());
    }

    @Test
    void loginPicksEnglishOrTheFirstAdvertisedLanguage() throws IOException {
        String greeting = GREETING.replace("<lang>en</lang>", "<lang>ru</lang><lang>kk</lang>");
        EppClient client = factory().open(config(serve(greeting, LOGIN_OK)).build());
        resources.add(client);

        client.login();

        assertEquals(List.of("kk"), texts(SecureXml.parse(received.get(0)), "lang"));
    }

    @Test
    void loginWithoutACommonObjectNamespaceIsRefusedLocally() throws IOException {
        String hostOnly =
                GREETING.replaceAll(
                        "<objURI>.*</objURI>", "<objURI>urn:ietf:params:xml:ns:host-1.0</objURI>");
        EppClient client = factory().open(config(serve(hostOnly)).build());
        resources.add(client);

        IllegalStateException failure = assertThrows(IllegalStateException.class, client::login);

        assertEquals(
                "Selected profile has no object URIs supported by the server",
                failure.getMessage());
        assertEquals(EppClient.State.CONNECTED, client.state());
        assertTrue(received.isEmpty());
    }

    @Test
    void closeIsIdempotent() throws IOException {
        EppClient client = connect();

        client.close();
        client.close();

        assertEquals(EppClient.State.CLOSED, client.state());
        assertThrows(IllegalStateException.class, client::login);
    }

    @Test
    void missingProfileIsRefusedBeforeConnecting() {
        EppClientConfig config = config(1).profile(null).build();

        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> factory().open(config));

        assertEquals("Explicit server.profile is required before connecting", failure.getMessage());
    }

    @Test
    void incompatibleServerIsReportedAndTheConnectionClosed() throws IOException {
        int port = serve(GREETING);
        TestProfile picky = TestProfile.of("1", "needs host-1.0");
        EppSessionFactory factory =
                new EppSessionFactory(ProfileRegistry.of(picky), new ProfileSelector());

        ProfileSelectionException failure =
                assertThrows(
                        ProfileSelectionException.class,
                        () -> factory.open(config(port).profile(picky).build()));

        assertTrue(failure.getMessage().contains("needs host-1.0"), failure.getMessage());
        assertEquals("Loopback test server", failure.report().greeting().serverId());
    }

    @Test
    void serverThatDoesNotGreetIsRejected() throws IOException {
        int port = serve(response("<result code=\"2502\"><msg>Busy</msg></result>"));

        EppClientException failure =
                assertThrows(EppClientException.class, () -> factory().open(config(port).build()));

        assertTrue(failure.getMessage().contains("2502"), failure.getMessage());
    }
}
