package kz.kaznic.eppclient.profile;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A profile is named by its version, ignoring case and surrounding whitespace. */
class ProfileTest {
    private static final TestProfile KZ = TestProfile.of("v1");
    private static final TestProfile TEST = TestProfile.of("1");

    @ParameterizedTest
    @ValueSource(strings = {"v1", "V1", " v1 ", " V1 ", "\tv1\n"})
    void versionMatchesIgnoringCaseAndSurroundingWhitespace(String setting) {
        assertTrue(KZ.matches(setting), setting);
    }

    @Test
    void otherVersionsMatchTheirOwnSettings() {
        assertTrue(TestProfile.of("v2").matches("V2"));
        assertTrue(TestProfile.of("v10").matches("v10"));
        assertTrue(TestProfile.of("Beta").matches("beta"));
        assertTrue(TEST.matches(" 1 "));
        assertFalse(TEST.matches("v1"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "", " ", "auto", "AUTO", "2026", " 2026 ", "kz:2026", "kz:v1", "v2", "v0", "v01",
                "v10", "kz", ":1", "v1.0", "2026:x"
            })
    void otherSettingsMatchNothing(String setting) {
        assertFalse(KZ.matches(setting), setting);
    }

    @Test
    void nullMatchesNothing() {
        assertFalse(KZ.matches(null));
        assertFalse(TEST.matches(null));
    }
}
