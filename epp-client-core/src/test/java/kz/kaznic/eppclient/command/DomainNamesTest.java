package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Domain and host names are normalised to lower-case A-labels and checked against RFC 1035. */
class DomainNamesTest {
    @ParameterizedTest
    @CsvSource({
        "example.kz, example.kz",
        "' Example.KZ ', example.kz",
        "sub-domain.example.kz, sub-domain.example.kz",
        "пример.рф, xn--e1afmkfd.xn--p1ai",
        "ПРИМЕР.РФ, xn--e1afmkfd.xn--p1ai",
        "xn--e1afmkfd.xn--p1ai, xn--e1afmkfd.xn--p1ai",
        "123.kz, 123.kz"
    })
    void namesAreNormalisedToLowerCaseAscii(String input, String expected) {
        assertEquals(expected, DomainNames.normalize(input, "domain name"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void missingNameIsRequired(String value) {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> DomainNames.normalize(value, "domain name"));

        assertEquals("domain name is required", failure.getMessage());
    }

    @ParameterizedTest
    @CsvSource({
        "example.kz., trailing dot",
        "kz, at least two labels",
        "example.123, top-level label cannot be numeric",
        "a..kz, ''"
    })
    void invalidNamesAreRejectedWithAReason(String name, String reason) {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> DomainNames.normalize(name, "domain name"));

        assertTrue(failure.getMessage().startsWith("Invalid domain name "), failure.getMessage());
        assertTrue(failure.getMessage().contains(reason), failure.getMessage());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "under_score.kz",
                "space here.kz",
                "ex*mple.kz",
                "a/b.kz",
                "-bad.kz",
                "bad-.kz"
            })
    void nonLdhCharactersAreRejected(String name) {
        assertThrows(
                IllegalArgumentException.class, () -> DomainNames.normalize(name, "domain name"));
    }

    @Test
    void malformedALabelIsRejected() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> DomainNames.normalize("xn--a.kz", "domain name"));

        assertTrue(failure.getMessage().contains("malformed A-label"), failure.getMessage());
    }

    @Test
    void labelLengthIsLimitedTo63() {
        String label63 = "a".repeat(63);

        assertEquals(label63 + ".kz", DomainNames.normalize(label63 + ".kz", "domain name"));
        assertThrows(
                IllegalArgumentException.class,
                () -> DomainNames.normalize(label63 + "a.kz", "domain name"));
    }

    @Test
    void nameLengthIsLimitedTo253() {
        String label = "a".repeat(63);
        String name253 = String.join(".", label, label, label, "a".repeat(58)) + ".kz";
        assertEquals(DomainNames.MAX_NAME_LENGTH, name253.length());

        assertEquals(name253, DomainNames.normalize(name253, "domain name"));
        String tooLong = String.join(".", label, label, label, label) + ".kz";
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> DomainNames.normalize(tooLong, "domain name"));
        assertTrue(failure.getMessage().contains("253"), failure.getMessage());
    }

    @Test
    void fieldNameAppearsInTheMessage() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> DomainNames.normalize("bad_host.kz", "nameserver"));

        assertTrue(failure.getMessage().startsWith("Invalid nameserver"), failure.getMessage());
    }

    @Test
    void toUnicodeIsLenient() {
        assertEquals("пример.рф", DomainNames.toUnicode("xn--e1afmkfd.xn--p1ai"));
        assertEquals("example.kz", DomainNames.toUnicode("example.kz"));
        assertEquals("", DomainNames.toUnicode(null));
        assertEquals(" ", DomainNames.toUnicode(" "));
    }

    @Test
    void zoneMembershipRequiresALabelBoundary() {
        assertTrue(DomainNames.isWithin("example.kz", "example.kz"));
        assertTrue(DomainNames.isWithin("ns1.example.kz", "example.kz"));
        assertFalse(DomainNames.isWithin("badexample.kz", "example.kz"));
        assertFalse(DomainNames.isWithin("example.kz", "ns1.example.kz"));
    }
}
