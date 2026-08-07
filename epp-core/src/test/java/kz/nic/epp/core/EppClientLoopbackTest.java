package kz.nic.epp.core;

import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EppClientLoopbackTest {
    @Test
    void exchangesGreetingAndResponseOverTcp() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CountDownLatch served = new CountDownLatch(1);
            Thread serverThread = Thread.ofPlatform().start(() -> {
                try (Socket socket = server.accept()) {
                    EppFrameCodec.writeFrame(socket.getOutputStream(), greeting().getBytes(StandardCharsets.UTF_8), 1024 * 1024);
                    EppFrameCodec.readFrame(socket.getInputStream(), 1024 * 1024);
                    EppFrameCodec.writeFrame(socket.getOutputStream(), response().getBytes(StandardCharsets.UTF_8), 1024 * 1024);
                    served.countDown();
                } catch (Exception ignored) {
                    // The assertion below reports a failed or incomplete exchange.
                }
            });

            EppConnectionOptions options = EppConnectionOptions.builder("127.0.0.1", server.getLocalPort())
                    .connectTimeout(Duration.ofSeconds(3)).readTimeout(Duration.ofSeconds(3)).build();
            try (EppClient client = EppClient.connect(options)) {
                assertEquals("Test server", client.greeting().greeting().orElseThrow().serverId());
                assertEquals(1000, client.send("<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><hello/></epp>")
                        .response().orElseThrow().result().code());
            }
            assertTrue(served.await(3, TimeUnit.SECONDS));
            serverThread.join(3000);
        }
    }

    private static String greeting() {
        return "<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><greeting>"
                + "<svID>Test server</svID><svDate>2026-01-01T00:00:00Z</svDate>"
                + "<svcMenu><version>1.0</version><lang>en</lang>"
                + "<objURI>urn:ietf:params:xml:ns:domain-1.0</objURI></svcMenu>"
                + "</greeting></epp>";
    }

    private static String response() {
        return "<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><response>"
                + "<result code='1000'><msg>Command completed successfully.</msg></result>"
                + "<trID><clTRID>ABC</clTRID><svTRID>XYZ</svTRID></trID>"
                + "</response></epp>";
    }
}
