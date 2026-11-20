package kz.newt.eppclient.web.session;

import static org.junit.jupiter.api.Assertions.*;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.profile.ProfilePreference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Real RFC 5734 frames on loopback; no access to a registry or the user's profiles. */
@ResourceLock("system-properties")
class AutomaticPollTest {
    @TempDir Path root;
    private EppConnectionService service;
    private String previousDirectory;
    private MockRegistry registry;
    private EppClientConfig config;

    @AfterEach
    void close() throws Exception {
        if (service != null) service.stop();
        if (registry != null) registry.close();
        if (previousDirectory == null) System.clearProperty("epp.configDirectory");
        else System.setProperty("epp.configDirectory", previousDirectory);
    }

    private EppConnectionService connect() throws Exception {
        previousDirectory = System.getProperty("epp.configDirectory");
        System.setProperty("epp.configDirectory", root.toString());
        registry = new MockRegistry();
        service = new EppConnectionService();
        config =
                EppClientConfig.builder()
                        .host("127.0.0.1")
                        .port(registry.listener.getLocalPort())
                        .tls(false)
                        .allowPlaintextForOte(true)
                        .credentials("mock", "mock-password")
                        .profile(ProfilePreference.parse("v1"))
                        .connectTimeout(Duration.ofSeconds(2))
                        .readTimeout(Duration.ofSeconds(2))
                        .build();
        assertTrue(
                service.connectConfigured(config, new Properties())
                        .get(5, TimeUnit.SECONDS)
                        .connected());
        return service;
    }

    @Test
    void storesBeforeAckAndDoesNotDuplicateMessageOnRetry() throws Exception {
        connect();
        registry.onAck =
                () -> {
                    var scope = service.historyScope(service.status());
                    assertEquals(
                            1,
                            service.pollMessages().count(scope, false),
                            "commit must precede ack");
                };
        registry.refuseFirstAck = true;
        assertEquals(1, service.pollNow().get(5, TimeUnit.SECONDS));
        var scope = service.historyScope(service.status());
        assertEquals(1, service.pollMessages().count(scope, true));
        assertFalse(service.indicators().pollNote().isBlank());
        assertEquals(0, service.pollNow().get(5, TimeUnit.SECONDS));
        assertEquals(1, service.pollMessages().count(scope, false));
        assertEquals(0, service.pollMessages().count(scope, true));
        assertEquals(0, service.indicators().queueCount());
        assertEquals(2, registry.acks.get());
        assertTrue(service.status().connected());
        assertNull(registry.failure);
    }

    @Test
    void storageFailureLeavesMessageInRegistry() throws Exception {
        connect();
        Files.createDirectory(service.pollMessages().database());
        service.pollNow().get(5, TimeUnit.SECONDS);
        assertEquals(0, registry.acks.get());
        assertTrue(service.indicators().pollNote().contains("SQLite"));
        assertTrue(service.status().connected());
    }

    @Test
    void unknownPayloadIsStoredWithXmlBeforeAck() throws Exception {
        connect();
        registry.brokenCount = true;
        assertEquals(1, service.pollNow().get(5, TimeUnit.SECONDS));
        var stored =
                service.pollMessages().list(service.historyScope(service.status()), false, 0, 10);
        assertEquals(1, stored.size());
        assertEquals("Не разобрано", stored.getFirst().kind());
        assertTrue(stored.getFirst().responseXml().contains("many"));
        assertTrue(stored.getFirst().acknowledged());
        assertTrue(service.status().connected());
    }

    @Test
    void automaticPollingIsOffUnlessEnabled() throws Exception {
        connect();
        assertFalse(service.indicators().settings().polling());
        service.hello().get(5, TimeUnit.SECONDS);
        assertEquals(0, registry.requests.stream().filter(s -> s.contains("<poll")).count());
    }

    @Test
    void enabledPollingStartsOnLoginAndKeepAliveUsesTheSameWorker() throws Exception {
        connect();
        Properties settings = new Properties();
        settings.setProperty("session.pollMinutes", "15");
        service.connectConfigured(config, settings).get(5, TimeUnit.SECONDS);
        assertEquals(1, service.pollNow().get(5, TimeUnit.SECONDS));
        assertEquals(1, registry.acks.get());
        assertTrue(service.indicators().settings().polling());
        var clock = EppConnectionService.class.getDeclaredField("lastExchange");
        clock.setAccessible(true);
        clock.setLong(service, System.nanoTime() - TimeUnit.MINUTES.toNanos(10));
        var tick = EppConnectionService.class.getDeclaredMethod("tick");
        tick.setAccessible(true);
        tick.invoke(service);
        // A worker barrier: all background work queued by tick has completed before this hello.
        service.hello().get(5, TimeUnit.SECONDS);
        assertEquals(2, registry.requests.stream().filter(s -> s.contains("<hello")).count());
    }

    @Test
    void closedIdleSessionReconnectsWithSavedAccountBeforeTheNextCommand() throws Exception {
        connect();
        Properties values =
                AccountStore.configure(null, "mock", "mock-password", "127.0.0.1", config.port());
        AccountStore.tls(values, false);
        service.accounts().save(values);
        assertTrue(
                service.connect("mock", EppConnectionService.AddressOverride.NONE)
                        .get(5, TimeUnit.SECONDS)
                        .connected());
        var session = service.status();
        registry.closeOnHello = true;
        var clock = EppConnectionService.class.getDeclaredField("lastExchange");
        clock.setAccessible(true);
        clock.setLong(service, System.nanoTime() - TimeUnit.MINUTES.toNanos(10));
        service.hello().get(5, TimeUnit.SECONDS);
        assertSame(session, service.status());
        assertTrue(service.status().connected());
        assertEquals(3, registry.requests.stream().filter(s -> s.contains("<login")).count());
    }

    @Test
    void messagesAreScopedToTheSessionThatRequestedCollection() throws Exception {
        connect();
        var oldSession = service.status();
        service.connectConfigured(config, new Properties()).get(5, TimeUnit.SECONDS);
        assertThrows(Exception.class, () -> service.pollNow(oldSession).get(5, TimeUnit.SECONDS));
        assertEquals(0, registry.acks.get());
    }

    @Test
    void changingEndpointOnReconnectInvalidatesRawCommandAndUsesNewStorageScope() throws Exception {
        connect();
        Properties values =
                AccountStore.configure(null, "mock", "mock-password", "127.0.0.1", config.port());
        AccountStore.tls(values, false);
        service.accounts().save(values);
        service.connect("mock", EppConnectionService.AddressOverride.NONE).get(5, TimeUnit.SECONDS);
        var oldSession = service.status();
        var oldScope = service.historyScope(oldSession);
        try (MockRegistry other = new MockRegistry()) {
            values.setProperty("server.port", Integer.toString(other.listener.getLocalPort()));
            service.accounts().save(values);
            registry.closeOnHello = true;
            var clock = EppConnectionService.class.getDeclaredField("lastExchange");
            clock.setAccessible(true);
            clock.setLong(service, System.nanoTime() - TimeUnit.MINUTES.toNanos(10));
            String raw =
                    "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command><poll op=\"req\"/></command></epp>";
            assertThrows(
                    Exception.class,
                    () -> service.executeXml(raw, oldSession).get(5, TimeUnit.SECONDS));
            assertNotSame(oldSession, service.status());
            assertEquals(0, other.requests.stream().filter(s -> s.contains("<poll")).count());
            var currentScope = service.historyScope(service.status());
            assertEquals(other.listener.getLocalPort(), currentScope.port());
            assertEquals(1, service.pollNow().get(5, TimeUnit.SECONDS));
            assertEquals(1, service.pollMessages().count(currentScope, false));
            assertEquals(0, service.pollMessages().count(oldScope, false));
        }
    }

    @Test
    void newSessionStartsItsOwnRoundDuringTheOldRoundPause() throws Exception {
        connect();
        CountDownLatch acked = new CountDownLatch(1);
        registry.onAck = acked::countDown;
        var oldRound = service.pollNow();
        assertTrue(acked.await(5, TimeUnit.SECONDS));
        Properties settings = new Properties();
        settings.setProperty("session.pollMinutes", "15");
        service.connectConfigured(config, settings).get(5, TimeUnit.SECONDS);
        var newRound = service.pollNow();
        assertNotSame(oldRound, newRound);
        newRound.get(5, TimeUnit.SECONDS);
        oldRound.get(5, TimeUnit.SECONDS);
        assertEquals(2, registry.acks.get());
    }

    private static final class MockRegistry implements AutoCloseable {
        private static final String NS = "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\">";
        private static final String GREETING =
                NS
                        + "<greeting><svID>Loopback</svID><svDate>2026-11-20T00:00:00Z</svDate>"
                        + "<svcMenu><version>1.0</version><lang>en</lang><objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>"
                        + "<objURI>urn:ietf:params:xml:ns:domain-1.0</objURI><svcExtension><extURI>http://www.nic.kz/contact-ext-1.0</extURI>"
                        + "</svcExtension></svcMenu></greeting></epp>";
        final ServerSocket listener;
        final Thread thread;
        final AtomicInteger acks = new AtomicInteger();
        final List<String> requests = new CopyOnWriteArrayList<>();
        volatile boolean refuseFirstAck;
        volatile boolean brokenCount;
        volatile boolean closeOnHello;
        volatile Checked onAck = () -> {};
        volatile Throwable failure;
        volatile Socket socket;
        volatile boolean closing;

        MockRegistry() throws Exception {
            listener = new ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"));
            thread =
                    Thread.ofPlatform()
                            .daemon()
                            .start(
                                    () -> {
                                        while (!closing) {
                                            try (Socket connection = listener.accept()) {
                                                socket = connection;
                                                connection.setSoTimeout(10000);
                                                var in =
                                                        new DataInputStream(
                                                                connection.getInputStream());
                                                var out =
                                                        new DataOutputStream(
                                                                connection.getOutputStream());
                                                send(out, GREETING);
                                                boolean delivered = false;
                                                while (true) {
                                                    int length = in.readInt();
                                                    String request =
                                                            new String(
                                                                    in.readNBytes(length - 4),
                                                                    StandardCharsets.UTF_8);
                                                    requests.add(request);
                                                    if (request.contains("<hello")) {
                                                        if (closeOnHello) {
                                                            closeOnHello = false;
                                                            break;
                                                        }
                                                        send(out, GREETING);
                                                        continue;
                                                    }
                                                    if (request.contains("<logout")) {
                                                        send(out, response(1500, ""));
                                                        break;
                                                    }
                                                    if (request.contains("<poll")
                                                            && request.contains("op=\"ack\"")) {
                                                        onAck.run();
                                                        int n = acks.incrementAndGet();
                                                        if (refuseFirstAck && n == 1)
                                                            send(out, response(2400, ""));
                                                        else {
                                                            delivered = true;
                                                            send(
                                                                    out,
                                                                    response(
                                                                            1000,
                                                                            "<msgQ count=\"0\"/>"));
                                                        }
                                                    } else if (request.contains("<poll")) {
                                                        send(
                                                                out,
                                                                delivered
                                                                        ? response(1300, "")
                                                                        : response(
                                                                                1301,
                                                                                "<msgQ count=\""
                                                                                        + (brokenCount
                                                                                                ? "many"
                                                                                                : "1")
                                                                                        + "\" id=\"42\"><qDate>2026-11-20T00:00:00Z</qDate><msg>Registry notice</msg></msgQ>"));
                                                    } else send(out, response(1000, ""));
                                                }
                                            } catch (EOFException ignored) {
                                            } catch (Throwable e) {
                                                if (!closing) failure = e;
                                            }
                                        }
                                    });
        }

        private static String response(int code, String extra) {
            return NS
                    + "<response><result code=\""
                    + code
                    + "\"><msg>Test reply</msg></result>"
                    + extra
                    + "<trID><svTRID>MOCK</svTRID></trID></response></epp>";
        }

        private static void send(DataOutputStream out, String xml) throws Exception {
            byte[] bytes = xml.getBytes(StandardCharsets.UTF_8);
            out.writeInt(bytes.length + 4);
            out.write(bytes);
            out.flush();
        }

        public void close() throws Exception {
            closing = true;
            listener.close();
            if (socket != null) socket.close();
            thread.join(3000);
            assertFalse(thread.isAlive());
        }

        @FunctionalInterface
        interface Checked {
            void run() throws Exception;
        }
    }
}
