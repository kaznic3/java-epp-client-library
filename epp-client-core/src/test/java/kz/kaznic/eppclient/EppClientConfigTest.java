package kz.kaznic.eppclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Duration;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Connection settings are validated once, at build time, and never leak the password. */
class EppClientConfigTest {
    private static EppClientConfig.Builder valid() {
        return EppClientConfig.builder()
                .host("epp.example.kz")
                .credentials("registrar", "s3cret-pass")
                .profile(TestProfile.DEFAULT);
    }

    @Test
    void defaultsAreSecureAndConventional() {
        EppClientConfig config = EppClientConfig.builder().host("epp.example.kz").build();

        assertEquals(700, config.port());
        assertEquals(EppClientConfig.DEFAULT_PORT, config.port());
        assertTrue(config.tls());
        assertFalse(config.allowPlaintextForOte());
        assertEquals(Duration.ofSeconds(10), config.connectTimeout());
        assertEquals(Duration.ofSeconds(30), config.readTimeout());
        assertEquals("", config.login());
        assertEquals("", config.password());
        assertNull(config.profile());
        assertEquals(EppClientConfig.TlsConfig.systemDefault(), config.tlsConfig());
    }

    @Test
    void hostIsTrimmed() {
        assertEquals("epp.example.kz", valid().host("  epp.example.kz \t").build().host());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankHostIsRejected(String host) {
        assertThrows(IllegalArgumentException.class, () -> valid().host(host).build());
    }

    @Test
    void missingHostIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> valid().host(null).build());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 700, 65_535})
    void portsInRangeAreAccepted(int port) {
        assertEquals(port, valid().port(port).build().port());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 65_536, Integer.MAX_VALUE})
    void portsOutOfRangeAreRejected(int port) {
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> valid().port(port).build());

        assertEquals("Invalid port", failure.getMessage());
    }

    @Test
    void plaintextRequiresTheExplicitOteException() {
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> valid().tls(false).build());
        assertTrue(failure.getMessage().contains("allowPlaintextForOte"), failure.getMessage());

        EppClientConfig ote = valid().tls(false).allowPlaintextForOte(true).build();
        assertFalse(ote.tls());
        assertTrue(ote.allowPlaintextForOte());
    }

    @Test
    void timeoutBoundsAreOneMillisecondToIntMaxMilliseconds() {
        Duration max = Duration.ofMillis(Integer.MAX_VALUE);

        EppClientConfig config =
                valid().connectTimeout(Duration.ofMillis(1)).readTimeout(max).build();

        assertEquals(Duration.ofMillis(1), config.connectTimeout());
        assertEquals(max, config.readTimeout());
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, -1, 0, Integer.MAX_VALUE + 1L})
    void timeoutsOutOfRangeAreRejected(long millis) {
        Duration value = Duration.ofMillis(millis);

        assertThrows(IllegalArgumentException.class, () -> valid().connectTimeout(value).build());
        assertThrows(IllegalArgumentException.class, () -> valid().readTimeout(value).build());
    }

    @Test
    void subMillisecondTimeoutIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> valid().readTimeout(Duration.ofNanos(999_999)).build());
    }

    @Test
    void nullTimeoutOrTlsSettingsAreRejected() {
        assertThrows(NullPointerException.class, () -> valid().connectTimeout(null).build());
        assertThrows(NullPointerException.class, () -> valid().readTimeout(null).build());
        assertThrows(NullPointerException.class, () -> valid().tlsConfig(null).build());
    }

    @Test
    void profilePinsThatExactProfile() {
        TestProfile profile = TestProfile.of("2");

        assertSame(profile, valid().profile(profile).build().profile());
    }

    @Test
    void nullProfileLeavesItUnset() {
        assertNull(valid().profile(null).build().profile());
    }

    @Test
    void nullCredentialsBecomeEmptyStrings() {
        EppClientConfig config = valid().credentials(null, null).build();

        assertEquals("", config.login());
        assertEquals("", config.password());
    }

    @Test
    void toBuilderCopiesEverySettingAndAllowsACredentialChange() {
        EppClientConfig.TlsConfig tls =
                new EppClientConfig.TlsConfig(
                        Path.of("client.p12"),
                        "kp",
                        "PKCS12",
                        Path.of("trust.jks"),
                        "tp",
                        "JKS",
                        true);
        EppClientConfig original =
                valid().port(1700)
                        .tls(false)
                        .allowPlaintextForOte(true)
                        .connectTimeout(Duration.ofSeconds(3))
                        .readTimeout(Duration.ofSeconds(4))
                        .profile(TestProfile.DEFAULT)
                        .tlsConfig(tls)
                        .build();

        EppClientConfig copy = original.toBuilder().build();
        EppClientConfig changed = original.toBuilder().credentials("other", "new-pass").build();

        assertEquals(original.host(), copy.host());
        assertEquals(1700, copy.port());
        assertFalse(copy.tls());
        assertTrue(copy.allowPlaintextForOte());
        assertEquals(Duration.ofSeconds(3), copy.connectTimeout());
        assertEquals(Duration.ofSeconds(4), copy.readTimeout());
        assertEquals("registrar", copy.login());
        assertEquals("s3cret-pass", copy.password());
        assertSame(original.profile(), copy.profile());
        assertEquals(tls, copy.tlsConfig());
        assertEquals("other", changed.login());
        assertEquals("new-pass", changed.password());
        assertEquals("s3cret-pass", original.password());
    }

    @Test
    void toStringDoesNotRevealThePassword() {
        assertFalse(valid().build().toString().contains("s3cret-pass"));
    }

    @Test
    void hostnameVerificationCannotBeDisabled() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new EppClientConfig.TlsConfig(null, "", "", null, "", "", false));

        assertEquals("tls.verifyHostname must be true", failure.getMessage());
    }

    @Test
    void tlsDefaultsReplaceNullPasswordsAndBlankStoreTypes() {
        EppClientConfig.TlsConfig tls =
                new EppClientConfig.TlsConfig(null, null, " ", null, null, null, true);

        assertEquals("", tls.keyStorePassword());
        assertEquals("PKCS12", tls.keyStoreType());
        assertEquals("", tls.trustStorePassword());
        assertEquals("PKCS12", tls.trustStoreType());
    }

    @Test
    void tlsToStringMasksStorePasswords() {
        EppClientConfig.TlsConfig tls =
                new EppClientConfig.TlsConfig(
                        Path.of("client.p12"),
                        "key-secret",
                        "PKCS12",
                        null,
                        "trust-secret",
                        "JKS",
                        true);

        String text = tls.toString();

        assertFalse(text.contains("key-secret"), text);
        assertFalse(text.contains("trust-secret"), text);
        assertTrue(text.contains("keyStorePassword=***"), text);
        assertTrue(text.contains("trustStoreType=JKS"), text);
        assertTrue(text.contains("client.p12"), text);
    }
}
