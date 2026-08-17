package kz.newt.eppclient;

import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Диагностика неудачных команд: обрыв соединения и неразобранный ответ должны
 * объяснять причину и отдавать вызывающему сам ответ сервера.
 */
@Evidence(level = Evidence.Level.LOCAL_TRANSPORT, source = "Local deterministic TCP registry",
        section = "Transport EOF and malformed response payload",
        capturedOrReviewed = "2026-08-14")
class EppClientFailureDiagnosticsTest {
    @Test
    void closedConnectionExplainsItselfInsteadOfReportingNull() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CompletableFuture<Void> served = CompletableFuture.runAsync(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10_000);
                    EppClient.writeFrame(socket, greeting());
                    assertTrue(EppClient.readFrame(socket).contains("<login"));
                    EppClient.writeFrame(socket, success());
                    // Команда прочитана, но ответ не отправлен: сервер закрывает сокет.
                    assertTrue(EppClient.readFrame(socket).contains("<contact:check"));
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            });

            EppCommandFactory commands = EppCommandFactories.forSpecification(
                    EppSpecification.KAZNIC_2026_06_01);
            try (EppClient client = EppClient.connect(new EppSettings(
                    "127.0.0.1", server.getLocalPort(), false, "registrar", "secret"))) {
                assertTrue(client.login().isSuccess());
                EppClientException failure = assertThrows(EppClientException.class,
                        () -> client.execute(commands.contactCheck().addId("C-1").build()));

                assertEquals(EppFailureCategory.TRANSPORT, failure.category());
                assertTrue(failure.sessionCorrupted());
                assertFalse(failure.getMessage().contains("null"),
                        "EOF не должен превращаться в «transport failed: null»");
                assertTrue(failure.getMessage().contains("closed the connection"),
                        () -> "непонятное сообщение: " + failure.getMessage());
                assertTrue(failure.responseXml().isEmpty(), "ответа не было вовсе");
            }
            served.get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void malformedResponseKeepsTheServerXmlForDiagnostics() throws Exception {
        String malformed = """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response>
                  <result code="1000"><msg>ok</msg></result><resData>
                    <contact:creData xmlns:contact="urn:ietf:params:xml:ns:contact-1.0">
                      <contact:id>C-1</contact:id>
                    </contact:creData>
                  </resData>
                  <extension><x:pw xmlns:x="urn:example">server-secret</x:pw></extension>
                  <trID><clTRID>C</clTRID><svTRID>S</svTRID></trID>
                </response></epp>
                """;
        try (ServerSocket server = new ServerSocket(0)) {
            CompletableFuture<Void> served = CompletableFuture.runAsync(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10_000);
                    EppClient.writeFrame(socket, greeting());
                    assertTrue(EppClient.readFrame(socket).contains("<login"));
                    EppClient.writeFrame(socket, success());
                    assertTrue(EppClient.readFrame(socket).contains("<contact:create"));
                    EppClient.writeFrame(socket, malformed);
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            });

            var commands = EppCommandFactories.kazNic2026();
            try (EppClient client = EppClient.connect(new EppSettings(
                    "127.0.0.1", server.getLocalPort(), false, "registrar", "secret"))) {
                assertTrue(client.login().isSuccess());
                EppClientException failure = assertThrows(EppClientException.class,
                        () -> client.execute(commands.contactCreate()
                                .id("C-1")
                                .postalInfo(new kz.newt.eppclient.command.PostalInfo.Builder()
                                        .name("Alice").organization("Example LLC").street("Abai 1")
                                        .city("Almaty").province("Almaty").postalCode("050000")
                                        .country("KZ").build())
                                .email("a@example.kz").voice("+7.7270000000").fax("+7.7270000001")
                                .authInfo("secret")
                                .residenceDetails("KZ", "IIN", "123456789013")
                                .build()));

                assertEquals(EppFailureCategory.PROTOCOL, failure.category());
                String returned = failure.responseXml().orElseThrow();
                assertTrue(returned.contains("creData"), "вызывающий получает сам ответ сервера");
                assertFalse(returned.contains("server-secret"), "секреты в ответе замаскированы");
            }
            served.get(10, TimeUnit.SECONDS);
        }
    }

    private static String greeting() {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting>
                  <svID>Diagnostics Registry</svID><svDate>2026-08-14T00:00:00Z</svDate>
                  <svcMenu><version>1.0</version><lang>en</lang>
                    <objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>
                    <svcExtension>
                      <extURI>urn:kaznic:params:xml:ns:contact-ext-1.0</extURI>
                    </svcExtension>
                  </svcMenu>
                </greeting></epp>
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
}
