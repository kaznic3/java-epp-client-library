package kz.nic.epp.core;

import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EppTlsLoopbackTest {
    private static final String PASSWORD = "changeit";

    @Test
    void exchangesGreetingAndResponseOverTlsWithHostnameVerification() throws Exception {
        Path directory = Files.createTempDirectory("epp-tls-loopback");
        Path serverStore = directory.resolve("server.p12");
        Path trustStore = directory.resolve("trust.p12");
        Path certificate = directory.resolve("server.crt");
        keytool(directory, "-genkeypair", "-alias", "server", "-keyalg", "RSA",
                "-keysize", "2048", "-validity", "2", "-storetype", "PKCS12",
                "-keystore", serverStore.toString(), "-storepass", PASSWORD,
                "-keypass", PASSWORD, "-dname", "CN=localhost", "-ext", "SAN=dns:localhost");
        keytool(directory, "-exportcert", "-rfc", "-alias", "server",
                "-keystore", serverStore.toString(), "-storepass", PASSWORD,
                "-file", certificate.toString());
        keytool(directory, "-importcert", "-noprompt", "-alias", "server",
                "-file", certificate.toString(), "-keystore", trustStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD);

        SSLContext serverContext = TlsContextFactory.fromKeyStores(
                serverStore, PASSWORD.toCharArray(), null, null);
        SSLContext clientContext = TlsContextFactory.fromKeyStores(
                null, null, trustStore, PASSWORD.toCharArray());

        CountDownLatch served = new CountDownLatch(1);
        AtomicReference<Throwable> serverError = new AtomicReference<>();
        try (SSLServerSocket server = (SSLServerSocket) serverContext.getServerSocketFactory()
                .createServerSocket(0)) {
            Thread serverThread = Thread.ofPlatform().start(() -> {
                try (SSLSocket socket = (SSLSocket) server.accept()) {
                    socket.startHandshake();
                    EppFrameCodec.writeFrame(socket.getOutputStream(), greeting().getBytes(StandardCharsets.UTF_8),
                            1024 * 1024);
                    EppFrameCodec.readFrame(socket.getInputStream(), 1024 * 1024);
                    EppFrameCodec.writeFrame(socket.getOutputStream(), response().getBytes(StandardCharsets.UTF_8),
                            1024 * 1024);
                } catch (Throwable error) {
                    serverError.set(error);
                } finally {
                    served.countDown();
                }
            });

            EppConnectionOptions options = EppConnectionOptions.builder("localhost", server.getLocalPort())
                    .tls(true)
                    .sslContext(clientContext)
                    .connectTimeout(Duration.ofSeconds(5))
                    .readTimeout(Duration.ofSeconds(5))
                    .build();
            try (EppClient client = EppClient.connect(options)) {
                assertEquals("Test server", client.greeting().greeting().orElseThrow().serverId());
                assertEquals(1000, client.send("<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><hello/></epp>")
                        .response().orElseThrow().result().code());
            }
            assertTrue(served.await(5, TimeUnit.SECONDS));
            serverThread.join(5000);
        }
        assertNull(serverError.get(), () -> "TLS server failed: " + serverError.get());
    }

    private static void keytool(Path directory, String... arguments) throws Exception {
        String executable = System.getProperty("os.name").toLowerCase().contains("win")
                ? "keytool.exe" : "keytool";
        Path javaHomeTool = Path.of(System.getProperty("java.home"), "bin", executable);
        List<String> command = new java.util.ArrayList<>();
        command.add(Files.isExecutable(javaHomeTool) ? javaHomeTool.toString() : executable);
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .start();
        String output;
        try (InputStream input = process.getInputStream()) {
            output = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(0, process.waitFor(), output);
    }

    private static String greeting() {
        return "<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><greeting>"
                + "<svID>Test server</svID><svDate>2026-01-01T00:00:00Z</svDate>"
                + "<svcMenu><version>1.0</version><lang>en</lang></svcMenu>"
                + "</greeting></epp>";
    }

    private static String response() {
        return "<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><response>"
                + "<result code='1000'><msg>Command completed successfully.</msg></result>"
                + "<trID><clTRID>ABC</clTRID><svTRID>XYZ</svTRID></trID>"
                + "</response></epp>";
    }
}
