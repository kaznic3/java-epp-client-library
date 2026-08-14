package kz.newt.eppclient;

import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import kz.newt.eppclient.response.EppResponses;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Evidence(level = Evidence.Level.LOCAL_TRANSPORT, source = "Local deterministic TCP registry",
        section = "EPP framing, capabilities and idle hello", capturedOrReviewed = "2026-08-13")
class EppClientTcpIntegrationTest {
    @Test
    void greetingNeedsOnlyHostAndPortOverPlainTcp() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CompletableFuture<Void> served = CompletableFuture.runAsync(() -> {
                try (Socket socket = server.accept()) {
                    EppClient.writeFrame(socket, """
                            <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting>
                              <svID>TCP Test Registry</svID><svDate>2026-08-13T00:00:00Z</svDate>
                              <svcMenu><version>1.0</version><lang>en</lang>
                                <objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>
                              </svcMenu>
                            </greeting></epp>
                            """);
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            });

            EppSettings connectionOnly = new EppSettings("127.0.0.1", server.getLocalPort(), false, "", "");
            try (EppClient client = EppClient.connect(connectionOnly)) {
                assertEquals("TCP Test Registry", client.greeting().serverId());
                assertFalse(client.isLoggedIn());
            }
            served.get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void unsupportedAccountWritesNoFrameAndKeepsAuthenticatedSessionUsable() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CompletableFuture<Void> served = CompletableFuture.runAsync(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10_000);
                    EppClient.writeFrame(socket, """
                            <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting>
                              <svID>Capability Registry</svID><svDate>2026-08-13T00:00:00Z</svDate>
                              <svcMenu><version>1.0</version><lang>en</lang>
                                <objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>
                              </svcMenu>
                            </greeting></epp>
                            """);
                    assertTrue(EppClient.readFrame(socket).contains("<login"));
                    EppClient.writeFrame(socket, success());
                    String firstCommandAfterLogin = EppClient.readFrame(socket);
                    assertTrue(firstCommandAfterLogin.contains("<contact:check"),
                            "unsupported account command must not write an EPP frame");
                    EppClient.writeFrame(socket, contactCheckResponse());
                    assertTrue(EppClient.readFrame(socket).contains("<logout"));
                    EppClient.writeFrame(socket, success());
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            });
            EppCommandFactory commands = EppCommandFactories.forSpecification(
                    EppSpecification.KAZNIC_2026_06_01);
            EppSettings settings = new EppSettings("127.0.0.1", server.getLocalPort(), false,
                    "registrar", "secret");
            try (EppClient client = EppClient.connect(settings)) {
                assertTrue(client.login().isSuccess());
                EppClientException rejected = assertThrows(EppClientException.class,
                        () -> client.execute(commands.accountInfo().build()));
                assertEquals(EppFailureCategory.CAPABILITY, rejected.category());
                assertFalse(rejected.sessionCorrupted());
                EppReply<EppResponses.ContactCheck> reply =
                        client.execute(commands.contactCheck().addId("REAL-ID").build());
                assertTrue(reply.isSuccess());
                assertTrue(reply.data().orElseThrow().items().getFirst().available());
                assertTrue(client.logout().isSuccess());
            }
            served.get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void idleCommandSendsOneHelloAndDoesNotNegotiateNewlyAdvertisedExtension() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CompletableFuture<Void> served = CompletableFuture.runAsync(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10_000);
                    EppClient.writeFrame(socket, contactGreeting(""));
                    assertTrue(EppClient.readFrame(socket).contains("<login"));
                    EppClient.writeFrame(socket, success());
                    assertTrue(EppClient.readFrame(socket).contains("<hello"));
                    EppClient.writeFrame(socket, contactGreeting(
                            "<svcExtension><extURI>urn:kaznic:params:xml:ns:account-1.0</extURI></svcExtension>"));
                    assertTrue(EppClient.readFrame(socket).contains("<contact:check"));
                    EppClient.writeFrame(socket, contactCheckResponse());
                    String next = EppClient.readFrame(socket);
                    assertTrue(next.contains("<contact:check"), "a second immediate command must not send hello");
                    EppClient.writeFrame(socket, contactCheckResponse());
                    assertTrue(EppClient.readFrame(socket).contains("<logout"),
                            "newly advertised account extension must not write a command before a new login");
                    EppClient.writeFrame(socket, success());
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            });
            EppCommandFactory commands = EppCommandFactories.forSpecification(
                    EppSpecification.KAZNIC_2026_06_01);
            try (EppClient client = EppClient.connect(new EppSettings(
                    "127.0.0.1", server.getLocalPort(), false, "registrar", "secret"))) {
                assertTrue(client.login().isSuccess());
                var activity = EppClient.class.getDeclaredField("lastNetworkActivityNanos");
                activity.setAccessible(true);
                activity.setLong(client, 0L);
                assertTrue(client.execute(commands.contactCheck().addId("AAA").build()).isSuccess());
                assertTrue(client.execute(commands.contactCheck().addId("BBB").build()).isSuccess());
                assertTrue(client.capabilities().advertisedExtensionUris()
                        .contains(EppXml.ACCOUNT_EXTENSION_URI));
                assertFalse(client.capabilities().negotiatedExtensionUris()
                        .containsKey(EppXml.ACCOUNT_EXTENSION_URI));
                assertThrows(EppClientException.class,
                        () -> client.execute(commands.accountInfo().build()));
                assertTrue(client.logout().isSuccess());
            }
            served.get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void idleHelloRejectedByServerDoesNotBlockTheTriggeringCommand() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CompletableFuture<Void> served = CompletableFuture.runAsync(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10_000);
                    EppClient.writeFrame(socket, contactGreeting(""));
                    assertTrue(EppClient.readFrame(socket).contains("<login"));
                    EppClient.writeFrame(socket, success());
                    assertTrue(EppClient.readFrame(socket).contains("<hello"));
                    // Some registries do not implement the optional hello command and
                    // answer with an ordinary EPP error instead of a greeting.
                    EppClient.writeFrame(socket, unknownCommandResponse());
                    assertTrue(EppClient.readFrame(socket).contains("<contact:check"));
                    EppClient.writeFrame(socket, contactCheckResponse());
                    assertTrue(EppClient.readFrame(socket).contains("<logout"));
                    EppClient.writeFrame(socket, success());
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            });
            EppCommandFactory commands = EppCommandFactories.forSpecification(
                    EppSpecification.KAZNIC_2026_06_01);
            try (EppClient client = EppClient.connect(new EppSettings(
                    "127.0.0.1", server.getLocalPort(), false, "registrar", "secret"))) {
                assertTrue(client.login().isSuccess());
                var activity = EppClient.class.getDeclaredField("lastNetworkActivityNanos");
                activity.setAccessible(true);
                activity.setLong(client, 0L);
                assertTrue(client.execute(commands.contactCheck().addId("AAA").build()).isSuccess());
                assertTrue(client.logout().isSuccess());
            }
            served.get(10, TimeUnit.SECONDS);
        }
    }

    private static String contactGreeting(String extension) {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting>
                  <svID>Idle Registry</svID><svDate>2026-08-13T00:00:00Z</svDate>
                  <svcMenu><version>1.0</version><lang>en</lang>
                    <objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>%s
                  </svcMenu>
                </greeting></epp>
                """.formatted(extension);
    }

    private static String unknownCommandResponse() {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response>
                  <result code="2000"><msg>Unknown command</msg></result>
                  <trID><clTRID>unknown clTrId</clTRID><svTRID>S</svTRID></trID>
                </response></epp>
                """;
    }

    private static String success() {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response>
                  <result code="1000"><msg>ok</msg></result>
                  <trID><clTRID>C</clTRID><svTRID>S</svTRID></trID>
                </response></epp>
                """;
    }

    private static String contactCheckResponse() {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response>
                  <result code="1000"><msg>ok</msg></result><resData>
                    <contact:chkData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0">
                      <contact:cd><contact:id avail="1">REAL-ID</contact:id></contact:cd>
                    </contact:chkData>
                  </resData><trID><clTRID>C</clTRID><svTRID>S</svTRID></trID>
                </response></epp>
                """;
    }
}
