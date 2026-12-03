package kz.nic.eppclient.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Parsing of the server.profile setting, including the former family name of saved accounts. */
class ProfilePreferenceTest {
    @Test
    void versionLabelPinsTheKzFamily() {
        assertEquals(new ProfileId("kz", "v1"), ProfilePreference.parse("v1").pinned());
        assertEquals(new ProfileId("kz", "v2"), ProfilePreference.parse(" V2 ").pinned());
    }

    @Test
    void exactIdentifierIsKept() {
        assertEquals(new ProfileId("kz", "2026"), ProfilePreference.parse("kz:2026").pinned());
        assertEquals(new ProfileId("test", "1"), ProfilePreference.parse("test:1").pinned());
    }

    @Test
    void formerFamilyOfSavedAccountsIsReadAsKz() {
        assertEquals(new ProfileId("kz", "2026"), ProfilePreference.parse("kaznic:2026").pinned());
        assertEquals(new ProfileId("kz", "v1"), ProfilePreference.parse("KazNIC:v1").pinned());
    }

    @Test
    void missingOrAutomaticProfileIsRejected() {
        for (String value : new String[] {null, " ", "auto"})
            assertThrows(IllegalArgumentException.class, () -> ProfilePreference.parse(value));
    }
}
