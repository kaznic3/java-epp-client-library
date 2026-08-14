package kz.newt.eppclient;

import kz.newt.eppclient.command.DnsSecCreate;
import kz.newt.eppclient.command.DnsSecKeyData;
import kz.newt.eppclient.command.ServerLocation;
import kz.newt.eppclient.response.EppResponses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Evidence(level = Evidence.Level.LOCAL_TRANSPORT, source = "Ephemeral local PKCS12 client/server identities",
        section = "Mutual TLS, hostname verification and namespace aliases", capturedOrReviewed = "2026-08-13")
class EppClientMtlsIntegrationTest {
    private static final String PASSWORD = "changeit";

    @Test
    void mutualTlsFramingAndAliasNegotiationWork(@TempDir Path temp) throws Exception {
        Path serverKeys = temp.resolve("server.p12");
        Path clientKeys = temp.resolve("client.p12");
        Path serverTrust = temp.resolve("server-trust.p12");
        Path clientTrust = temp.resolve("client-trust.p12");
        createIdentity(serverKeys, "server", "CN=localhost", "SAN=dns:localhost");
        createIdentity(clientKeys, "client", "CN=epp-test-client", null);
        trustCertificate(serverKeys, "server", temp.resolve("server.cer"), clientTrust);
        trustCertificate(clientKeys, "client", temp.resolve("client.cer"), serverTrust);

        SSLContext serverContext = sslContext(serverKeys, serverTrust);
        try (SSLServerSocket server = (SSLServerSocket) serverContext.getServerSocketFactory().createServerSocket(0)) {
            server.setNeedClientAuth(true);
            CompletableFuture<Void> serverTask = CompletableFuture.runAsync(() -> serve(server));
            EppTlsSettings tls = new EppTlsSettings(clientKeys, PASSWORD, "PKCS12", clientTrust, PASSWORD, "PKCS12");
            EppSettings settings = new EppSettings(
                    "localhost", server.getLocalPort(), true, "client", "login-secret", tls);
            EppCommandFactory factory = EppCommandFactories.forSpecification(EppSpecification.KAZNIC_2026_06_01);
            try (EppClient client = EppClient.connect(settings)) {
                assertEquals("Test Registry", client.greeting().serverId());
                assertEquals("http://nic.kz/account-1.0",
                        client.capabilities().selectedExtensionUris().get(EppXml.ACCOUNT_EXTENSION_URI));
                assertTrue(client.negotiatedExtensionUris().isEmpty(),
                        "extensions are advertised but not negotiated before login");
                assertTrue(client.login().isSuccess());
                assertEquals("http://nic.kz/account-1.0",
                        client.negotiatedExtensionUris().get(EppXml.ACCOUNT_EXTENSION_URI));
                EppReply<EppResponses.AccountInfo> account = client.execute(factory.accountInfo().build());
                assertEquals("10.00", account.data().orElseThrow().balance().toPlainString());
                assertTrue(client.execute(factory.domainCreate().name("example.kz").registrant("C-1")
                        .authInfo("domain-secret").serverLocation(new ServerLocation("Abai 1", "Almaty", "Almaty"))
                        .registrationPurpose("Site").dnsSec(new DnsSecCreate.Builder()
                                .addKeyData(new DnsSecKeyData(257, 3, 12, "AQID")).build()).build()).isSuccess());
                assertTrue(client.logout().isSuccess());
            }
            serverTask.get(30, TimeUnit.SECONDS);
        }
    }

    private static void serve(SSLServerSocket server) {
        try (SSLSocket socket = (SSLSocket) server.accept()) {
            socket.setSoTimeout(20_000);
            socket.startHandshake();
            EppClient.writeFrame(socket, greeting());
            String login = EppClient.readFrame(socket);
            assertTrue(login.contains("http://nic.kz/account-1.0"));
            assertFalse(login.contains("urn:kaznic:params:xml:ns:account-1.0"));
            EppClient.writeFrame(socket, success());
            String account = EppClient.readFrame(socket);
            assertTrue(account.contains("xmlns:account=\"http://nic.kz/account-1.0\""));
            assertTrue(account.contains("<account:balance/>") && account.contains("<account:creditLimit/>")
                    && account.contains("<account:lockedAmount/>"));
            EppClient.writeFrame(socket, accountResponse());
            String domain = EppClient.readFrame(socket);
            assertTrue(domain.contains("xmlns:srvloc=\"http://nic.kz/srvloc-1.0\""));
            assertTrue(domain.contains("xmlns:kz-law-ext=\"http://www.nic.kz/kz-law-ext-2.0\""));
            assertTrue(domain.contains("xmlns:secDNS=\"urn:ietf:params:xml:ns:secDNS-1.1\""));
            assertFalse(domain.contains("urn:kaznic:params:xml:ns:srvloc-1.0"));
            assertFalse(domain.contains("urn:kaznic:params:xml:ns:kz-law-ext-2.0"));
            EppClient.writeFrame(socket, domainCreateResponse());
            assertTrue(EppClient.readFrame(socket).contains("<logout"));
            EppClient.writeFrame(socket, success());
        } catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }

    private static String greeting() {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><greeting><svID>Test Registry</svID><svDate>2026-06-01T00:00:00Z</svDate>
                <svcMenu><version>1.0</version><lang>en</lang><objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>
                <objURI>urn:ietf:params:xml:ns:domain-1.0</objURI><objURI>urn:ietf:params:xml:ns:host-1.0</objURI>
                <svcExtension><extURI>http://nic.kz/account-1.0</extURI><extURI>http://nic.kz/srvloc-1.0</extURI>
                <extURI>http://www.nic.kz/kz-law-ext-2.0</extURI><extURI>urn:ietf:params:xml:ns:secDNS-1.1</extURI>
                </svcExtension></svcMenu></greeting></epp>
                """;
    }

    private static String success() {
        return "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><response><result code=\"1000\"><msg>ok</msg></result><trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>";
    }

    private static String accountResponse() {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response><result code="1000"><msg>ok</msg></result><resData>
                <account:infData xmlns:account="http://nic.kz/account-1.0"><account:balance>10.00</account:balance>
                <account:creditLimit>2.00</account:creditLimit><account:lockedAmount>1.00</account:lockedAmount></account:infData>
                </resData><trID><clTRID>C</clTRID><svTRID>S</svTRID></trID></response></epp>
                """;
    }

    private static String domainCreateResponse() {
        return """
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><response>
                  <result code="1000"><msg>ok</msg></result><resData>
                    <domain:creData xmlns:domain="urn:ietf:params:xml:ns:domain-1.0">
                      <domain:name>example.kz</domain:name>
                      <domain:crDate>2026-06-01T00:00:00Z</domain:crDate>
                      <domain:exDate>2027-06-01</domain:exDate>
                    </domain:creData>
                  </resData><trID><clTRID>C</clTRID><svTRID>S</svTRID></trID>
                </response></epp>
                """;
    }

    private static void createIdentity(Path store, String alias, String dname, String extension) throws Exception {
        var args = new java.util.ArrayList<>(java.util.List.of("-genkeypair", "-alias", alias, "-keyalg", "RSA",
                "-keysize", "2048", "-validity", "2", "-dname", dname, "-storetype", "PKCS12",
                "-keystore", store.toString(), "-storepass", PASSWORD, "-keypass", PASSWORD, "-noprompt"));
        if (extension != null) { args.add("-ext"); args.add(extension); }
        keytool(args);
    }

    private static void trustCertificate(Path sourceStore, String alias, Path certificate, Path trustStore) throws Exception {
        keytool(java.util.List.of("-exportcert", "-alias", alias, "-keystore", sourceStore.toString(),
                "-storepass", PASSWORD, "-file", certificate.toString()));
        keytool(java.util.List.of("-importcert", "-alias", alias, "-file", certificate.toString(),
                "-keystore", trustStore.toString(), "-storetype", "PKCS12", "-storepass", PASSWORD, "-noprompt"));
    }

    private static void keytool(java.util.List<String> arguments) throws Exception {
        String executable = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "keytool.exe" : "keytool").toString();
        java.util.List<String> command = new java.util.ArrayList<>();
        command.add(executable);
        command.addAll(arguments);
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(0, process.waitFor(), output);
    }

    private static SSLContext sslContext(Path keyStorePath, Path trustStorePath) throws Exception {
        KeyStore keys = load(keyStorePath);
        KeyStore trust = load(trustStorePath);
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keys, PASSWORD.toCharArray());
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(trust);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);
        return context;
    }

    private static KeyStore load(Path path) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream input = Files.newInputStream(path)) { store.load(input, PASSWORD.toCharArray()); }
        return store;
    }
}
