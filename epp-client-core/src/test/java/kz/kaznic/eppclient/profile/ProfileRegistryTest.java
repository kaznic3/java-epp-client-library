package kz.kaznic.eppclient.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;

/** Installed profiles are unique by version, ignoring case. */
class ProfileRegistryTest {

    @Test
    void settingFindsTheProfileByVersion() {
        TestProfile v1 = TestProfile.of("v1");
        TestProfile v2 = TestProfile.of("v2");

        ProfileRegistry registry = ProfileRegistry.of(v1, v2);

        assertSame(v1, registry.find("v1").orElseThrow());
        assertSame(v1, registry.find(" V1 ").orElseThrow());
        assertSame(v2, registry.find("v2").orElseThrow());
        assertEquals(2, registry.profiles().size());
        assertTrue(registry.find("v3").isEmpty());
        assertTrue(registry.find("2026").isEmpty());
        assertTrue(registry.find("kz:2026").isEmpty());
        assertTrue(registry.find("kz:v1").isEmpty());
        assertTrue(registry.find("auto").isEmpty());
        assertTrue(registry.find("").isEmpty());
        assertTrue(registry.find(null).isEmpty());
    }

    @Test
    void duplicateVersionIsRejected() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ProfileRegistry.of(TestProfile.of("v1"), TestProfile.of("v1")));

        assertEquals("Duplicate profile version v1: v1 is already installed", failure.getMessage());
    }

    @Test
    void versionsDifferingOnlyInCaseAreRejected() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                ProfileRegistry.of(
                                        TestProfile.of("v1"),
                                        TestProfile.of("v2"),
                                        TestProfile.of("V1")));

        assertEquals("Duplicate profile version V1: v1 is already installed", failure.getMessage());
    }

    @Test
    void emptyRegistryIsRejected() {
        assertThrows(IllegalArgumentException.class, ProfileRegistry::of);
    }

    @Test
    void coreAloneDiscoversNoProfiles() {
        // epp-client-core lists no Profile in META-INF/services; profiles come from profile
        // modules.
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, ProfileRegistry::discover);

        assertEquals("No EPP profiles are installed", failure.getMessage());
    }
}
