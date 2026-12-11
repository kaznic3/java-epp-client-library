package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;

/** RFC 5733 contact:update: one change at least, client statuses, one postalInfo per type. */
class ContactUpdateTest {
    private static final Profile PROFILE = TestProfile.DEFAULT;

    private static ContactUpdate.Builder named() {
        return new ContactUpdate.Builder(PROFILE).id("contact-01");
    }

    @Test
    void updateWithoutChangesIsRejected() {
        assertEquals(
                "contact:update has no changes",
                assertThrows(IllegalArgumentException.class, () -> named().build()).getMessage());
    }

    @Test
    void optionalFieldsStayNullUnlessChanged() {
        ContactUpdate update = named().email(" new@example.kz ").build();

        assertEquals("new@example.kz", update.email());
        assertNull(update.voice());
        assertNull(update.authInfo());
        assertNull(update.residenceDetails());
    }

    @Test
    void emptyAuthInfoCountsAsAChange() {
        assertEquals("", named().authInfo("").build().authInfo());
    }

    @Test
    void contactStatusesAreChecked() {
        assertEquals(
                List.of("clientDeleteProhibited"),
                named().addStatus("clientDeleteProhibited").build().addStatuses());
        assertThrows(IllegalArgumentException.class, () -> named().addStatus("clientHold"));
    }

    @Test
    void atMostOnePostalInfoPerType() {
        PostalInfo intInfo = new PostalInfo("int", "A", null, null, null, null, null, null);
        PostalInfo locInfo = new PostalInfo("loc", "Б", null, null, null, null, null, null);

        assertEquals(
                2, named().postalInfo(intInfo).postalInfo(locInfo).build().postalInfo().size());
        assertThrows(
                IllegalArgumentException.class,
                () -> named().postalInfo(intInfo).postalInfo(intInfo).build());
    }

    @Test
    void phonesAndEmailAreValidatedWhenGiven() {
        assertThrows(IllegalArgumentException.class, () -> named().voice("12345").build());
        assertThrows(IllegalArgumentException.class, () -> named().fax("+7 1").build());
        assertThrows(IllegalArgumentException.class, () -> named().email("x").build());
    }

    @Test
    void residenceDetailsTravelAsAnExtension() {
        ResidenceDetails residence = new ResidenceDetails("KZ", "IIN", "123456789012");

        ContactUpdate update = named().residenceDetails(residence).build();

        assertEquals(residence, update.residenceDetails());
        assertEquals(List.of(residence), update.extensions());
    }

    @Test
    void toStringHidesAuthInfo() {
        assertFalse(
                named().authInfo("contact-secret").build().toString().contains("contact-secret"));
    }
}
