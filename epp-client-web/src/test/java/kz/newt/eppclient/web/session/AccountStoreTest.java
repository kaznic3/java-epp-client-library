package kz.newt.eppclient.web.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** accounts.sqlite in a temporary settings directory; no registry server is contacted. */
class AccountStoreTest {
    private static final String TEST_HOST = "testepp.example.kz";
    private static final String PRODUCTION_HOST = "epp.example.kz";

    @TempDir Path root;

    @Test
    void sessionSettingsRoundTripDoesNotRewriteCredentialsOrTls() throws Exception {
        AccountStore store = new AccountStore(root);
        Properties values = AccountStore.configure(null, "Registrar-A", "secret", TEST_HOST, 4121);
        values.setProperty("tls.verifyHostname", "true");
        store.save(values);
        assertEquals(AccountStore.SessionSettings.OFF, store.sessionSettings("registrar-a"));
        var settings = new AccountStore.SessionSettings(15, new java.math.BigDecimal("1000.50"));
        store.saveSessionSettings("REGISTRAR-A", settings);
        assertEquals(settings, store.sessionSettings("registrar-a"));
        Properties saved = store.settings("Registrar-A");
        assertEquals("secret", saved.getProperty("credentials.password"));
        assertEquals("true", saved.getProperty("tls.verifyHostname"));
        store.saveSessionSettings("Registrar-A", AccountStore.SessionSettings.OFF);
        assertEquals(AccountStore.SessionSettings.OFF, store.sessionSettings("Registrar-A"));
    }

    @Test
    void legacyProfileWithCredentialsIsImportedAndBackedUpWithoutPassword() throws Exception {
        write(
                "profiles/Registrar-A.properties",
                "credentials.login=Registrar-A",
                "credentials.password=first-secret",
                "server.host=" + TEST_HOST,
                "server.port=3121",
                "server.profile=v1",
                "server.tls=false",
                "server.allowPlaintextForOte=true");

        AccountStore store = new AccountStore(root);

        assertEquals(List.of("Registrar-A"), store.accounts());
        Properties saved = store.settings("registrar-a");
        assertEquals("first-secret", saved.getProperty("credentials.password"));
        assertEquals(TEST_HOST, saved.getProperty("server.host"));
        assertFalse(Files.exists(root.resolve("profiles/Registrar-A.properties")));
        Path backup = root.resolve("old/profiles/Registrar-A.properties");
        String backupText = Files.readString(backup, StandardCharsets.UTF_8);
        assertFalse(backupText.contains("first-secret"), backupText);
        assertTrue(backupText.contains("credentials.password="), backupText);
        if (Dpapi.available()) {
            String stored = storedValue("credentials.password");
            assertTrue(stored.startsWith("dpapi:"), "password must be stored encrypted");
        }
    }

    @Test
    void legacySecretsFileAndRememberedChoiceAreImported() throws Exception {
        write(
                "profiles/profile1.properties",
                "server.host=" + PRODUCTION_HOST,
                "server.port=700",
                "server.profile=kaznic:2026");
        write(
                "secrets.properties",
                "profile.profile1.credentials.login=registrar-b",
                "profile.profile1.credentials.password=second-secret");
        write("login.properties", "login.profile=profiles/profile1.properties", "login.auto=true");

        AccountStore store = new AccountStore(root);

        assertEquals(List.of("registrar-b"), store.accounts());
        assertEquals(
                "second-secret", store.settings("registrar-b").getProperty("credentials.password"));
        assertEquals(new AccountStore.Preferences("registrar-b", true), store.preferences());
        assertEquals("registrar-b", store.automatic());
        assertFalse(Files.exists(root.resolve("secrets.properties")));
        assertFalse(Files.exists(root.resolve("login.properties")));
        assertTrue(Files.exists(root.resolve("old/secrets.properties")));
        assertTrue(Files.exists(root.resolve("old/login.properties")));
        assertFalse(
                Files.readString(root.resolve("old/secrets.properties")).contains("second-secret"));
    }

    @Test
    void templateWithoutCredentialsStaysInProfiles() throws Exception {
        write(
                "profiles/testepp.properties",
                "server.host=" + TEST_HOST,
                "server.port=3121",
                "server.profile=v1",
                "server.tls=false",
                "server.allowPlaintextForOte=true");

        AccountStore store = new AccountStore(root);

        assertEquals(List.of(), store.accounts());
        assertTrue(Files.exists(root.resolve("profiles/testepp.properties")));
        assertEquals(TEST_HOST, store.template().getProperty("server.host"));
        assertEquals(0, store.importFiles());
    }

    @Test
    void savedAccountKeepsItsLoginCaseAndCanBeDeleted() throws IOException {
        AccountStore store = new AccountStore(root);
        store.save(AccountStore.configure(null, "Registrar-C", "pw-1", PRODUCTION_HOST, 700));
        store.savePreferences("Registrar-C", true);

        assertEquals("Registrar-C", store.save(account("registrar-c", "pw-2", PRODUCTION_HOST)));
        store.replacePassword("REGISTRAR-C", "pw-3");

        assertEquals(List.of("Registrar-C"), store.accounts());
        assertEquals("pw-3", store.settings("Registrar-C").getProperty("credentials.password"));
        store.delete("registrar-c");
        assertEquals(List.of(), store.accounts());
        assertNull(store.preferences().account());
    }

    @Test
    void baseForKeepsPlaintextSettingsOnlyForTheSameHost() throws IOException {
        AccountStore store = new AccountStore(root);
        Properties test = account("test-registrar", "pw-1", TEST_HOST);
        AccountStore.tls(test, false);
        test.setProperty("tls.verifyHostname", "true");
        store.save(test);

        Properties sameHost = store.baseFor("test-registrar", TEST_HOST.toUpperCase());
        assertEquals("false", sameHost.getProperty("server.tls"));
        assertEquals("true", sameHost.getProperty("server.allowPlaintextForOte"));

        Properties otherHost = store.baseFor("test-registrar", PRODUCTION_HOST);
        assertEquals("true", otherHost.getProperty("server.tls"));
        assertEquals("false", otherHost.getProperty("server.allowPlaintextForOte"));
        assertTrue(
                otherHost.stringPropertyNames().stream()
                        .noneMatch(name -> name.startsWith("tls.")));

        Properties byHost = store.baseFor(null, TEST_HOST);
        assertNotNull(byHost);
        assertEquals("test-registrar", byHost.getProperty("credentials.login"));
        assertNull(store.baseFor(null, "unknown.example.kz"));

        Properties moved =
                AccountStore.configure(sameHost, "prod-registrar", "pw-2", PRODUCTION_HOST, 700);
        assertTrue(AccountStore.tls(moved));
        assertEquals(PRODUCTION_HOST, moved.getProperty("server.host"));
    }

    private static Properties account(String login, String password, String host) {
        Properties values = new Properties();
        values.setProperty("server.profile", "kaznic:2026");
        return AccountStore.configure(values, login, password, host, 700);
    }

    @Test
    void oldSchemaPasswordsWithReservedPrefixesRemainLiteral() throws Exception {
        AccountStore store = new AccountStore(root);
        store.save(account("legacy", "initial", TEST_HOST));
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + store.database());
                Statement s = c.createStatement()) {
            s.executeUpdate("PRAGMA user_version = 1");
            s.executeUpdate(
                    "UPDATE account_settings SET value = 'plain:Abc123!' WHERE name = 'credentials.password'");
            s.executeUpdate(
                    "INSERT INTO account_settings (account_id, name, value) SELECT account_id, 'tls.keyStorePassword', 'dpapi:literal-value' FROM accounts");
        }
        AccountStore migrated = new AccountStore(root);
        Properties settings = migrated.settings("legacy");
        assertEquals("plain:Abc123!", settings.getProperty("credentials.password"));
        assertEquals("dpapi:literal-value", settings.getProperty("tls.keyStorePassword"));
        assertEquals(
                "plain:Abc123!",
                new AccountStore(root).settings("legacy").getProperty("credentials.password"));
    }

    @Test
    void conflictingImportKeepsTheNewSecretUntilReconciled() throws Exception {
        AccountStore store = new AccountStore(root);
        store.save(account("existing", "old-secret", TEST_HOST));
        write(
                "profiles/new.properties",
                "server.host=" + TEST_HOST,
                "server.profile=v1",
                "credentials.login=EXISTING",
                "credentials.password=new-secret");
        assertEquals(0, store.importFiles());
        assertEquals("old-secret", store.settings("existing").getProperty("credentials.password"));
        assertTrue(
                Files.readString(root.resolve("profiles/new.properties")).contains("new-secret"));
        write("profiles/profile1.properties", "server.host=" + TEST_HOST, "server.profile=v1");
        write("profiles/profile2.properties", "server.host=" + TEST_HOST, "server.profile=v1");
        write(
                "secrets.properties",
                "profile.profile1.credentials.login=existing",
                "profile.profile1.credentials.password=working-secret",
                "profile.profile2.credentials.login=fresh",
                "profile.profile2.credentials.password=fresh-secret");
        assertEquals(1, store.importFiles());
        assertTrue(Files.readString(root.resolve("secrets.properties")).contains("working-secret"));
        assertFalse(Files.readString(root.resolve("secrets.properties")).contains("fresh-secret"));
        assertEquals("fresh-secret", store.settings("fresh").getProperty("credentials.password"));
    }

    private void write(String name, String... lines) throws IOException {
        Path file = root.resolve(name);
        Files.createDirectories(file.getParent());
        Files.write(file, List.of(lines), StandardCharsets.UTF_8);
    }

    /** The value as stored in the database, bypassing decryption. */
    private String storedValue(String name) throws SQLException {
        try (Connection connection =
                        DriverManager.getConnection(
                                "jdbc:sqlite:" + root.resolve(AccountStore.DATABASE));
                PreparedStatement sql =
                        connection.prepareStatement(
                                "SELECT value FROM account_settings WHERE name = ?")) {
            sql.setString(1, name);
            try (ResultSet row = sql.executeQuery()) {
                assertTrue(row.next());
                return row.getString(1);
            }
        }
    }
}
