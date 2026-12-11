package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** srvloc-1.0 address lines and the kz-law-ext registration purpose. */
class ServerLocationTest {
    @Test
    void linesAreTrimmedAndInnerWhitespaceCollapsed() {
        ServerLocation location =
                new ServerLocation("  Abai \t 10 ", "Almaty\n", " Almaty  region ");

        assertEquals(new ServerLocation("Abai 10", "Almaty", "Almaty region"), location);
    }

    @Test
    void everyLineIsRequired() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new ServerLocation("Abai 10", " ", "Almaty"));

        assertEquals("srvloc:city is required", failure.getMessage());
        assertThrows(IllegalArgumentException.class, () -> new ServerLocation(null, "a", "b"));
        assertThrows(IllegalArgumentException.class, () -> new ServerLocation("a", "b", null));
    }

    @Test
    void linesAreLimitedTo255Characters() {
        assertEquals(255, new ServerLocation("s".repeat(255), "c", "p").street().length());
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new ServerLocation("s", "c", "p".repeat(256)));
        assertEquals("srvloc:sp must be at most 255 characters", failure.getMessage());
        // Collapsing happens before the length check.
        assertEquals(1, new ServerLocation("s", "c", " ".repeat(300) + "p").province().length());
    }

    @Test
    void registrationPurposeIsNormalisedAndRequired() {
        assertEquals("Online shop", new RegistrationPurpose("  Online \r\n shop ").text());
        assertThrows(IllegalArgumentException.class, () -> new RegistrationPurpose(" "));
        assertThrows(IllegalArgumentException.class, () -> new RegistrationPurpose(null));
    }
}
