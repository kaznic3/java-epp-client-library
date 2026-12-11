package kz.kaznic.eppclient.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;

/** Profile selection is explicit and explains itself when the greeting does not match. */
class ProfileSelectorTest {

    private static final EppGreeting GREETING = TestProfile.greeting();

    private final ProfileSelector selector = new ProfileSelector();
    private final TestProfile compatible = TestProfile.of("v1");
    private final TestProfile incompatible =
            TestProfile.of("alpha", "missing extension x", "wrong svID");
    private final ProfileRegistry registry = ProfileRegistry.of(compatible, incompatible);

    @Test
    void pinnedCompatibleProfileIsSelectedWithAReport() throws ProfileSelectionException {
        ProfileSelector.Selection selection = selector.select(GREETING, registry, compatible);

        assertSame(compatible, selection.profile());
        ProfileSelectionReport report = selection.report();
        assertEquals("v1", report.selected());
        assertEquals("Selected EPP profile v1", report.message());
        assertSame(GREETING, report.greeting());
        assertEquals("v1", report.requested());
    }

    @Test
    void candidatesAreReportedSortedByVersionWithTheirReasons() throws ProfileSelectionException {
        List<ProfileSelectionReport.Candidate> candidates =
                selector.select(GREETING, registry, compatible).report().candidates();

        assertEquals(List.of("alpha", "v1"), candidates.stream().map(c -> c.version()).toList());
        assertFalse(candidates.get(0).compatible());
        assertEquals(List.of("missing extension x", "wrong svID"), candidates.get(0).reasons());
        assertTrue(candidates.get(1).compatible());
        assertTrue(candidates.get(1).reasons().isEmpty());
    }

    @Test
    void missingProfileIsRefused() {
        ProfileSelectionException failure =
                assertThrows(
                        ProfileSelectionException.class,
                        () -> selector.select(GREETING, registry, null));

        assertEquals("Explicit server.profile is required", failure.getMessage());
        assertNull(failure.report().selected());
        assertNull(failure.report().requested());
        assertEquals(2, failure.report().candidates().size());
    }

    @Test
    void pinnedProfileNeedNotBeInstalled() throws ProfileSelectionException {
        TestProfile embedded = TestProfile.of("embedded");

        ProfileSelector.Selection selection = selector.select(GREETING, registry, embedded);

        assertSame(embedded, selection.profile());
        assertEquals("embedded", selection.report().selected());
        assertEquals(2, selection.report().candidates().size());
    }

    @Test
    void incompatiblePinnedProfileExplainsWhy() {
        ProfileSelectionException failure =
                assertThrows(
                        ProfileSelectionException.class,
                        () -> selector.select(GREETING, registry, incompatible));

        assertEquals(
                "Profile alpha is incompatible with the server: missing extension x;"
                        + " wrong svID",
                failure.getMessage());
        ProfileSelectionReport report = failure.report();
        assertNull(report.selected());
        assertEquals("alpha", report.requested());
        assertEquals(failure.getMessage(), report.message());
        assertSame(GREETING, report.greeting());
    }

    @Test
    void reportListsAreImmutableCopies() {
        var reasons = new java.util.ArrayList<>(List.of("a"));
        var candidate = new ProfileSelectionReport.Candidate("1", false, reasons);
        reasons.add("b");

        assertEquals(List.of("a"), candidate.reasons());
        assertThrows(UnsupportedOperationException.class, () -> candidate.reasons().add("c"));
    }
}
