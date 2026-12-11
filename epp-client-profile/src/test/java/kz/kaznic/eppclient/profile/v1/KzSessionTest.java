package kz.kaznic.eppclient.profile.v1;

import static kz.kaznic.eppclient.profile.v1.KzFixtures.response;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import kz.kaznic.eppclient.EppClient;
import kz.kaznic.eppclient.EppClientConfig;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.EppPreparedRequest;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.EppSessionFactory;
import kz.kaznic.eppclient.EppWireDecodeException;
import kz.kaznic.eppclient.EppWireExchange;
import kz.kaznic.eppclient.command.Poll;
import kz.kaznic.eppclient.profile.ProfileRegistry;
import kz.kaznic.eppclient.profile.ProfileSelectionException;
import kz.kaznic.eppclient.profile.ProfileSelector;
import kz.kaznic.eppclient.response.CheckResult;
import kz.kaznic.eppclient.response.PollResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * EppClient sessions with the .KZ profile against a scripted plaintext RFC 5734 server on the
 * loopback interface (OT&amp;E plaintext mode).
 */
class KzSessionTest {
    private static final String PASSWORD = "test-password-1";
    private static final String NEW_PASSWORD = "new-secret-2";

    private static final String GREETING =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><greeting>"
                    + "<svID>KZ loopback</svID><svDate>2026-11-20T00:00:00Z</svDate>"
                    + "<svcMenu><version>1.0</version><lang>ru</lang><lang>en</lang>"
                    + "<objURI>urn:ietf:params:xml:ns:domain-1.0</objURI>"
                    + "<objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>"
                    + "<objURI>urn:ietf:params:xml:ns:host-1.0</objURI>"
                    + "<svcExtension>"
                    + "<extURI>urn:kaznic:params:xml:ns:contact-ext-1.0</extURI>"
                    + "<extURI>urn:kaznic:params:xml:ns:kz-law-ext-2.0</extURI>"
                    + "<extURI>urn:kaznic:params:xml:ns:account-1.0</extURI>"
                    + "<extURI>urn:ietf:params:xml:ns:secDNS-1.1</extURI>"
                    + "<extURI>urn:example:unknown-1.0</extURI>"
                    + "</svcExtension></svcMenu></greeting></epp>";

    private static final String GREETING_WITHOUT_CONTACT_EXT =
            GREETING.replace("<extURI>urn:kaznic:params:xml:ns:contact-ext-1.0</extURI>", "");

    private static final String LOGIN_OK =
            response("<result code=\"1000\"><msg>Command completed successfully</msg></result>");

    private static final String LOGOUT_OK =
            response("<result code=\"1500\"><msg>Command completed; ending session</msg></result>");

    /** A poll message whose count is not a number: the strict codec rejects the whole reply. */
    private static final String BROKEN_POLL =
            response(
                    "<result code=\"1301\"><msg>ack to dequeue</msg></result>"
                            + "<msgQ count=\"many\" id=\"4242\"><msg>Notice</msg></msgQ>");

    private static final String EMPTY_QUEUE =
            response("<result code=\"1300\"><msg>No messages</msg></result>");

    private static final String CHECK_REPLY =
            response(
                    "<result code=\"1000\"><msg>Command completed successfully</msg></result>"
                            + "<resData><domain:chkData xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                            + "<domain:cd><domain:name avail=\"1\">example.kz</domain:name></domain:cd>"
                            + "</domain:chkData></resData>");

    private final List<AutoCloseable> resources = new ArrayList<>();
    private final List<Thread> servers = new ArrayList<>();
    private final List<String> requests = new CopyOnWriteArrayList<>();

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

    /** Starts a one-connection server that sends the greeting and answers each request in turn. */
    private EppClientConfig serve(String greeting, String... replies) throws IOException {
        ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        resources.add(listener);
        Thread server =
                Thread.ofVirtual()
                        .start(
                                () -> {
                                    try (Socket connection = listener.accept()) {
                                        var input =
                                                new DataInputStream(connection.getInputStream());
                                        var output =
                                                new DataOutputStream(connection.getOutputStream());
                                        write(output, greeting);
                                        for (String reply : replies) {
                                            requests.add(read(input));
                                            write(output, reply);
                                        }
                                        while (true) requests.add(read(input));
                                    } catch (IOException ignored) {
                                        // the client closed the connection; the test is over
                                    }
                                });
        servers.add(server);
        return EppClientConfig.builder()
                .host("127.0.0.1")
                .port(listener.getLocalPort())
                .tls(false)
                .allowPlaintextForOte(true)
                .connectTimeout(Duration.ofSeconds(5))
                .readTimeout(Duration.ofSeconds(5))
                .credentials("test-registrar", PASSWORD)
                .profile(new Profile())
                .build();
    }

    private EppClient connect(String... replies) throws IOException {
        EppClient client =
                new EppSessionFactory(ProfileRegistry.of(new Profile()), new ProfileSelector())
                        .open(serve(GREETING, replies));
        resources.add(client);
        return client;
    }

    @Test
    void greetingLoginCommandLogout() throws Exception {
        EppClient client = connect(LOGIN_OK, CHECK_REPLY, LOGOUT_OK);

        assertEquals(EppClient.State.CONNECTED, client.state());
        assertEquals(new Profile(), client.profile());
        assertEquals("v1", client.profileVersion());
        assertEquals("v1", client.selectionReport().selected());
        assertTrue(client.commands() instanceof CommandFactory);

        assertEquals(1000, client.login().result().code());
        assertEquals(EppClient.State.AUTHENTICATED, client.state());
        EppReply<CheckResult> check =
                client.execute(client.commands().domainCheck().name("example.kz").build());
        assertTrue(check.data().items().getFirst().available());
        EppReply<Void> logout = client.logout();
        assertTrue(logout.endsSession());
        assertEquals(EppClient.State.CLOSED, client.state());

        assertEquals(3, requests.size());
        String login = requests.get(0);
        assertTrue(login.contains("test-registrar"), login);
        assertTrue(login.contains("<lang>en</lang>") || login.contains(":lang>en<"), login);
        for (String uri :
                List.of(
                        ContactExtensionWire.NAMESPACE,
                        LawExtensionWire.NAMESPACE,
                        AccountWire.NAMESPACE,
                        "urn:ietf:params:xml:ns:secDNS-1.1",
                        "urn:ietf:params:xml:ns:host-1.0")) {
            assertTrue(login.contains(uri), uri + " missing in " + login);
        }
        assertFalse(login.contains("urn:example:unknown-1.0"), login);
        assertTrue(requests.get(1).contains("example.kz"), requests.get(1));
        assertTrue(requests.get(2).contains("logout"), requests.get(2));
    }

    @Test
    void registryRulesAreCheckedBeforeAnythingIsSent() throws Exception {
        EppClient client = connect(LOGIN_OK);
        client.login();

        assertThrows(
                IllegalArgumentException.class,
                () -> client.execute(client.commands().domainCheck().name("example.com").build()));

        assertEquals(EppClient.State.AUTHENTICATED, client.state());
        assertEquals(1, requests.size());
    }

    @Test
    void accountInfoRoundTrip() throws Exception {
        String reply =
                response(
                        "<result code=\"1000\"><msg>OK</msg></result>"
                                + "<resData><account:infData xmlns:account=\"urn:kaznic:params:xml:ns:account-1.0\">"
                                + "<account:balance>100.25</account:balance></account:infData></resData>");
        EppClient client = connect(LOGIN_OK, reply);
        client.login();
        var commands = (CommandFactory) client.commands();

        EppReply<AccountInfoResult> account =
                client.execute(commands.accountInfo().item(AccountInfo.Item.BALANCE).build());

        assertEquals(new BigDecimal("100.25"), account.data().balance());
        assertTrue(requests.get(1).contains(AccountWire.REQUEST_NAMESPACE), requests.get(1));
    }

    @Test
    void previewsMaskSecrets() throws Exception {
        EppClient client = connect(LOGIN_OK);

        String passwordChange = client.passwordChangePreview(NEW_PASSWORD);
        client.login();
        String preview =
                client.preview(
                        client.commands()
                                .domainInfo()
                                .name("example.kz")
                                .authInfo("Auth-Secret-71")
                                .build());

        assertFalse(passwordChange.contains(PASSWORD), passwordChange);
        assertFalse(passwordChange.contains(NEW_PASSWORD), passwordChange);
        assertTrue(passwordChange.contains("newPW"), passwordChange);
        assertFalse(preview.contains("Auth-Secret-71"), preview);
        assertTrue(preview.contains("***"), preview);
        assertEquals(1, requests.size());
    }

    @Test
    void undecodableReplyKeepsTheSessionAuthenticated() throws Exception {
        EppClient client = connect(LOGIN_OK, BROKEN_POLL, EMPTY_QUEUE);
        client.login();
        Poll request = client.commands().poll().request().build();

        assertThrows(EppClientException.class, () -> client.execute(request));

        assertEquals(EppClient.State.AUTHENTICATED, client.state());
        EppReply<PollResult> followUp = client.execute(request);
        assertEquals(1300, followUp.result().code());
    }

    @Test
    void wireExchangeKeepsBothDocumentsAndTheMessageIdForAck() throws Exception {
        EppClient client = connect(LOGIN_OK, BROKEN_POLL);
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
    void wireExchangeOfASuccessfulCommandKeepsBothDocuments() throws Exception {
        EppClient client = connect(LOGIN_OK, CHECK_REPLY);
        EppWireExchange<Void> login = client.loginWithWire();
        EppPreparedRequest<CheckResult> prepared =
                client.prepare(client.commands().domainCheck().name("example.kz").build());

        EppWireExchange<CheckResult> exchange = client.executePrepared(prepared);

        assertEquals(LOGIN_OK, login.responseXml());
        assertTrue(login.requestXml().contains(PASSWORD));
        assertFalse(login.withRedactedRequest().requestXml().contains(PASSWORD));
        assertEquals(prepared.xml(), exchange.requestXml());
        assertEquals(CHECK_REPLY, exchange.responseXml());
        assertFalse(exchange.toString().contains("example.kz"));
        assertThrows(IllegalStateException.class, () -> client.executePrepared(prepared));
    }

    @Test
    void undecodableReplyThatEndsTheSessionClosesIt() throws Exception {
        String closing =
                response(
                        "<result code=\"2500\"><msg>Command failed; server closing</msg></result>"
                                + "<msgQ count=\"many\" id=\"1\"/>");
        EppClient client = connect(LOGIN_OK, closing);
        client.login();

        assertThrows(
                IOException.class,
                () -> client.execute(client.commands().poll().request().build()));

        assertEquals(EppClient.State.CLOSED, client.state());
    }

    @Test
    void undecodableLoginReplyClosesTheSession() throws Exception {
        EppClient client = connect(BROKEN_POLL);

        assertThrows(EppWireDecodeException.class, client::login);

        assertEquals(EppClient.State.CLOSED, client.state());
    }

    @Test
    void undecodablePasswordChangeReplyMasksBothPasswords() throws Exception {
        EppClient client = connect(BROKEN_POLL);

        EppWireDecodeException failure =
                assertThrows(
                        EppWireDecodeException.class, () -> client.loginWithWire(NEW_PASSWORD));

        String request = failure.requestXml();
        assertFalse(request.contains(PASSWORD), request);
        assertFalse(request.contains(NEW_PASSWORD), request);
        assertTrue(request.contains("newPW"), request);
        assertTrue(request.contains("***"), request);
        assertTrue(request.contains("test-registrar"), request);
        assertEquals(BROKEN_POLL, failure.responseXml());
        assertTrue(failure.getMessage().startsWith("Cannot decode EPP response"));
        assertEquals(EppClient.State.CLOSED, client.state());
        // The password change itself went out on the wire.
        assertTrue(requests.getFirst().contains(NEW_PASSWORD));
    }

    @Test
    void greetingWithoutContactExtensionIsRefused() throws Exception {
        EppClientConfig config = serve(GREETING_WITHOUT_CONTACT_EXT);
        var factory =
                new EppSessionFactory(ProfileRegistry.of(new Profile()), new ProfileSelector());

        ProfileSelectionException failure =
                assertThrows(ProfileSelectionException.class, () -> factory.open(config));

        assertFalse(failure.report().candidates().getFirst().compatible());
        assertInstanceOf(IOException.class, failure);
    }
}
