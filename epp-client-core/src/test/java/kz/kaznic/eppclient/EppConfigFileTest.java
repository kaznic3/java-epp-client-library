package kz.kaznic.eppclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.UserPrincipal;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;
import kz.kaznic.eppclient.profile.ProfileRegistry;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Server profiles plus namespaced secrets.properties; saving settings that hold credentials. */
class EppConfigFileTest {
    /** Stands in for the .KZ profile, which core cannot depend on. */
    private static final TestProfile KZ = TestProfile.of("v1");

    private static final ProfileRegistry PROFILES = ProfileRegistry.of(KZ, TestProfile.of("test"));

    private Path root;

    /*
     * Not @TempDir: on Windows a scanner may briefly hold a just-replaced secrets file, so the
     * directory is not empty yet when JUnit deletes it and the test fails spuriously. The folder
     * lives under target/ and is removed on a best-effort basis.
     */
    @BeforeEach
    void createRoot() throws IOException {
        Path target = Files.createDirectories(Path.of("target", "test-config-files"));
        root = Files.createTempDirectory(target.toAbsolutePath(), "run-");
    }

    @AfterEach
    void deleteRoot() {
        try (Stream<Path> tree = Files.walk(root)) {
            for (Path path : tree.sorted(Comparator.reverseOrder()).toList()) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // left for mvn clean
                }
            }
        } catch (IOException ignored) {
            // left for mvn clean
        }
    }

    private Path profile(String name, String content) throws IOException {
        Path directory = Files.createDirectories(root.resolve("profiles"));
        return Files.writeString(directory.resolve(name), content, StandardCharsets.UTF_8);
    }

    private Path secrets(String content) throws IOException {
        return Files.writeString(root.resolve("secrets.properties"), content);
    }

    private static Properties properties(String... keyValues) {
        Properties properties = new Properties();
        for (int i = 0; i < keyValues.length; i += 2)
            properties.setProperty(keyValues[i], keyValues[i + 1]);
        return properties;
    }

    private List<Path> files() throws IOException {
        try (Stream<Path> listing = Files.list(root)) {
            return listing.sorted().toList();
        }
    }

    @Test
    void profileIsMergedWithItsOwnNamespacedSecrets() throws IOException {
        Path ote =
                profile(
                        "ote.properties",
                        """
                        server.host = epp.ote.example.kz
                        server.port = 1700
                        server.profile = v1
                        server.readTimeoutMillis = 5000
                        tls.trustStore = trust.p12
                        """);
        secrets(
                """
                profile.ote.credentials.login = registrar-1
                profile.ote.credentials.password = ote-secret
                profile.ote.tls.trustStorePassword = store-secret
                profile.ote.server.host = must-not-override
                profile.prod.credentials.password = prod-secret
                """);

        EppConfigFile file = EppConfigFile.load(ote, PROFILES);
        EppClientConfig client = file.client();

        assertEquals(ote.toAbsolutePath().normalize(), file.source());
        assertEquals("epp.ote.example.kz", client.host());
        assertEquals(1700, client.port());
        assertEquals(Duration.ofMillis(5000), client.readTimeout());
        assertEquals(Duration.ofSeconds(10), client.connectTimeout());
        assertSame(KZ, client.profile());
        assertEquals("registrar-1", client.login());
        assertEquals("ote-secret", client.password());
        assertEquals("store-secret", client.tlsConfig().trustStorePassword());
        assertEquals(
                root.resolve("profiles").resolve("trust.p12").toAbsolutePath().normalize(),
                client.tlsConfig().trustStore());
        assertNull(client.tlsConfig().keyStore());
        assertFalse(file.properties().containsValue("prod-secret"));
        assertFalse(file.properties().containsValue("must-not-override"));
    }

    @Test
    void secretsFileIsOptional() throws IOException {
        Path ote = profile("ote.properties", "server.host=h\nserver.profile=v1\n");

        EppClientConfig client = EppConfigFile.load(ote, PROFILES).client();

        assertEquals("", client.password());
        assertSame(KZ, client.profile());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "credentials.password",
                "credentials.login",
                "tls.keyStorePassword",
                "server.apiKey",
                "x.secretThing",
                "registry.authInfo",
                "session.token"
            })
    void secretsInsideTheProfileFileAreRejected(String key) throws IOException {
        Path ote = profile("ote.properties", "server.host=h\nserver.profile=v1\n" + key + "=x\n");

        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class, () -> EppConfigFile.load(ote, PROFILES));

        assertEquals(
                "Profile credentials must be stored in secrets.properties", failure.getMessage());
    }

    @Test
    void secretsFileSitsNextToTheProfilesFolderOrNextToTheProfile() {
        assertEquals(
                root.resolve("secrets.properties").toAbsolutePath(),
                EppConfigFile.secretsFile(root.resolve("profiles").resolve("ote.properties")));
        assertEquals(
                root.resolve("other").resolve("secrets.properties").toAbsolutePath(),
                EppConfigFile.secretsFile(root.resolve("other").resolve("ote.properties")));
    }

    @Test
    void secretPrefixIsDerivedFromTheFileName() {
        assertEquals("profile.ote.", EppConfigFile.secretPrefix(Path.of("ote.properties")));
        assertEquals("profile.Prod.", EppConfigFile.secretPrefix(Path.of("x", "Prod.PROPERTIES")));
        assertEquals("profile.plain.", EppConfigFile.secretPrefix(Path.of("plain")));
    }

    @Test
    void secretKeysAreRecognisedCaseInsensitively() {
        assertTrue(EppConfigFile.isSecret("Credentials.Login"));
        assertTrue(EppConfigFile.isSecret("tls.trustStorePASSWORD"));
        assertTrue(EppConfigFile.isSecret("domain.authInfo"));
        assertFalse(EppConfigFile.isSecret("server.host"));
        assertFalse(EppConfigFile.isSecret("server.profile"));
        assertFalse(EppConfigFile.isSecret("tls.verifyHostname"));
    }

    @Test
    void parseClientReportsMissingAndInvalidValues() {
        Path base = root;

        assertEquals(
                "Missing property server.host",
                assertThrows(
                                IllegalArgumentException.class,
                                () -> EppConfigFile.parseClient(properties(), base, PROFILES))
                        .getMessage());
        assertEquals(
                "Property server.port must be an integer",
                assertThrows(
                                IllegalArgumentException.class,
                                () ->
                                        EppConfigFile.parseClient(
                                                properties(
                                                        "server.host", "h",
                                                        "server.profile", "v1",
                                                        "server.port", "seven"),
                                                base,
                                                PROFILES))
                        .getMessage());
        assertEquals(
                "Property server.tls must be true or false",
                assertThrows(
                                IllegalArgumentException.class,
                                () ->
                                        EppConfigFile.parseClient(
                                                properties(
                                                        "server.host", "h",
                                                        "server.profile", "v1",
                                                        "server.tls", "yes"),
                                                base,
                                                PROFILES))
                        .getMessage());
    }

    @Test
    void parseClientRequiresAnExplicitProfile() {
        for (String missing : new String[] {null, "", " ", "auto", " AUTO "}) {
            java.util.Properties settings =
                    missing == null
                            ? properties("server.host", "h")
                            : properties("server.host", "h", "server.profile", missing);
            IllegalArgumentException failure =
                    assertThrows(
                            IllegalArgumentException.class,
                            () -> EppConfigFile.parseClient(settings, root, PROFILES));
            assertEquals(
                    "server.profile is required: use a profile version such as v1",
                    failure.getMessage());
        }
    }

    @Test
    void parseClientResolvesProfileVersionsThroughTheRegistry() {
        for (String setting : new String[] {"v1", "V1", " v1 ", " V1 "}) {
            assertSame(
                    KZ,
                    EppConfigFile.parseClient(
                                    properties("server.host", "h", "server.profile", setting),
                                    root,
                                    PROFILES)
                            .profile(),
                    setting);
        }
        assertSame(
                PROFILES.find("test").orElseThrow(),
                EppConfigFile.parseClient(
                                properties("server.host", "h", "server.profile", "TEST"),
                                root,
                                PROFILES)
                        .profile());
    }

    @Test
    void parseClientRejectsAnUnknownProfile() {
        for (String unknown : new String[] {"v2", "2026", "kz:2026", "kz:v1", "kz", "a:b:c"}) {
            IllegalArgumentException failure =
                    assertThrows(
                            IllegalArgumentException.class,
                            () ->
                                    EppConfigFile.parseClient(
                                            properties(
                                                    "server.host", "h", "server.profile", unknown),
                                            root,
                                            PROFILES));
            assertEquals(
                    "Unknown EPP profile " + unknown + "; installed profiles: [test, v1]",
                    failure.getMessage());
        }
    }

    @Test
    void parseClientHonoursPlaintextAndHostnameVerificationRules() {
        Properties plaintext =
                properties(
                        "server.host", "h",
                        "server.profile", "v1",
                        "server.tls", "false");
        assertThrows(
                IllegalArgumentException.class,
                () -> EppConfigFile.parseClient(plaintext, root, PROFILES));

        plaintext.setProperty("server.allowPlaintextForOte", " TRUE ");
        assertFalse(EppConfigFile.parseClient(plaintext, root, PROFILES).tls());

        Properties noVerify =
                properties(
                        "server.host", "h",
                        "server.profile", "v1",
                        "tls.verifyHostname", "false");
        assertThrows(
                IllegalArgumentException.class,
                () -> EppConfigFile.parseClient(noVerify, root, PROFILES));
    }

    @Test
    void ofCopiesTheGivenPropertiesAndHidesCredentialsInToString() {
        Properties input =
                properties(
                        "server.host", "h",
                        "server.profile", "v1",
                        "credentials.login", "registrar",
                        "credentials.password", "in-memory-secret");

        EppConfigFile file = EppConfigFile.of(root.resolve("desktop.properties"), input, PROFILES);
        input.setProperty("server.host", "changed");
        file.properties().setProperty("server.host", "changed-too");

        assertEquals("h", file.properties().getProperty("server.host"));
        assertEquals("in-memory-secret", file.client().password());
        assertFalse(file.toString().contains("in-memory-secret"), file.toString());
        assertTrue(file.toString().contains("credentials=<sensitive>"), file.toString());
    }

    @Test
    void writeReplacesTheFileAndLeavesNoTemporaryFile() throws IOException {
        Path file = secrets("profile.old.credentials.password=old-secret\n");
        Properties values = properties("profile.test.credentials.password", "new-secret");

        EppConfigFile.write(file, values);

        assertEquals(values, EppConfigFile.read(file));
        assertEquals(List.of(file), files());
    }

    @Test
    void writeCreatesMissingDirectoriesAndKeepsUnicode() throws IOException {
        Path file = root.resolve("nested").resolve("dir").resolve("settings.properties");

        EppConfigFile.write(file, properties("note", "Қазақстан"));

        assertEquals("Қазақстан", EppConfigFile.read(file).getProperty("note"));
    }

    @Test
    void updateSecretsPreservesOtherProfilesAndRejectsNonSecrets() throws IOException {
        Path ote = profile("ote.properties", "server.host=h\n");
        Path file = secrets("profile.prod.credentials.password=prod-secret\n");

        EppConfigFile.updateSecrets(ote, properties("credentials.password", "ote-secret"));

        Properties saved = EppConfigFile.read(file);
        assertEquals("prod-secret", saved.getProperty("profile.prod.credentials.password"));
        assertEquals("ote-secret", saved.getProperty("profile.ote.credentials.password"));
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> EppConfigFile.updateSecrets(ote, properties("server.host", "x")));
        assertEquals("Not a secret setting: server.host", failure.getMessage());
    }

    @Test
    void replacedPasswordIsSavedOnlyInTheSecretsFile() throws IOException {
        Path ote = profile("ote.properties", "server.host=h\nserver.profile=v1\n");
        Path file = secrets("profile.ote.credentials.password=old-secret\n");

        EppConfigFile.replacePassword(ote, "new-secret");

        assertEquals(
                "new-secret",
                EppConfigFile.read(file).getProperty("profile.ote.credentials.password"));
        assertFalse(Files.readString(ote).contains("new-secret"));
        assertEquals("new-secret", EppConfigFile.load(ote, PROFILES).client().password());
    }

    @Test
    void replacePasswordRequiresAValueAndAnExistingSavedPassword() throws IOException {
        Path ote = profile("ote.properties", "server.host=h\n");
        secrets("profile.other.credentials.password=x\n");

        assertThrows(IllegalArgumentException.class, () -> EppConfigFile.replacePassword(ote, ""));
        assertThrows(
                IllegalArgumentException.class, () -> EppConfigFile.replacePassword(ote, null));
        IllegalStateException failure =
                assertThrows(
                        IllegalStateException.class,
                        () -> EppConfigFile.replacePassword(ote, "new-secret"));
        assertEquals("Saved profile password is missing", failure.getMessage());
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void writtenSecretsAreLimitedToTheOwnerOnWindows() throws IOException {
        Path file = root.resolve("secrets.properties");

        EppConfigFile.write(file, properties("profile.ote.credentials.password", "secret"));

        AclFileAttributeView view = Files.getFileAttributeView(file, AclFileAttributeView.class);
        UserPrincipal user =
                FileSystems.getDefault()
                        .getUserPrincipalLookupService()
                        .lookupPrincipalByName(System.getProperty("user.name"));
        Set<UserPrincipal> allowed = new HashSet<>(List.of(view.getOwner(), user));
        List<AclEntry> entries = view.getAcl();
        assertFalse(entries.isEmpty());
        for (AclEntry entry : entries)
            assertTrue(allowed.contains(entry.principal()), "unexpected ACL entry " + entry);
    }
}
