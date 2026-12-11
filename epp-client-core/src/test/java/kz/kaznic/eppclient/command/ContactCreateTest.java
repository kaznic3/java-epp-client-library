package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** RFC 5733 contact:create validation, postal info and disclosure preferences. */
class ContactCreateTest {
    private static final Profile PROFILE = TestProfile.DEFAULT;

    static ContactCreate.Builder valid() {
        return new ContactCreate.Builder(PROFILE, ContactRules.standard())
                .id("contact-01")
                .name("John Doe")
                .street("1 Main St")
                .city("Almaty")
                .postalCode("050000")
                .country("kz")
                .voice("+7.7272000000")
                .email("john@example.kz")
                .authInfo("contact-pw");
    }

    @Test
    void validContactIsNormalised() {
        ContactCreate contact = valid().build();

        assertEquals("contact-01", contact.id());
        assertEquals("KZ", contact.country());
        assertEquals("", contact.organization());
        assertEquals("", contact.fax());
        assertEquals(List.of("1 Main St"), contact.streets());
        assertEquals("contact:create", contact.operation());
        assertNull(contact.disclose());
    }

    @Test
    void organizationAloneIsEnough() {
        ContactCreate contact = valid().name(null).organization("ACME LLP").build();

        assertEquals("", contact.name());
        assertEquals("ACME LLP", contact.organization());
    }

    @Test
    void nameOrOrganizationIsRequired() {
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> valid().name(" ").build());

        assertEquals("name or org is required", failure.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "seventeen-chars-x", "with space"})
    void identifierMustBeAClientIdentifier(String id) {
        assertThrows(IllegalArgumentException.class, () -> valid().id(id).build());
    }

    @Test
    void atMostThreeStreets() {
        valid().street("2").street("3").build();
        assertThrows(
                IllegalArgumentException.class,
                () -> valid().street("2").street("3").street("4").build());
    }

    @Test
    void cityAndCountryAreRequired() {
        assertThrows(IllegalArgumentException.class, () -> valid().city(null).build());
        assertThrows(IllegalArgumentException.class, () -> valid().country(null).build());
        assertThrows(IllegalArgumentException.class, () -> valid().country("KAZ").build());
    }

    @Test
    void lengthLimitsFollowRfc5733() {
        assertThrows(IllegalArgumentException.class, () -> valid().name("n".repeat(256)).build());
        assertThrows(
                IllegalArgumentException.class, () -> valid().postalCode("1".repeat(17)).build());
        valid().name("n".repeat(255)).postalCode("1".repeat(16)).build();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"87272000000", "+7 727 2000000", "+7.", "+1234.5", "+7.123456789012345"})
    void phoneMustBeE164(String phone) {
        assertThrows(IllegalArgumentException.class, () -> valid().voice(phone).build());
        assertThrows(IllegalArgumentException.class, () -> valid().fax(phone).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"no-at.kz", "a@b", "a b@c.kz", "a@@b.kz"})
    void emailMustLookLikeAnAddress(String email) {
        assertThrows(IllegalArgumentException.class, () -> valid().email(email).build());
    }

    @Test
    void emailAndAuthInfoAreRequired() {
        assertThrows(IllegalArgumentException.class, () -> valid().email(null).build());
        assertThrows(IllegalArgumentException.class, () -> valid().authInfo("").build());
    }

    @Test
    void localPostalInfoMustBeLocWithAnAddress() {
        PostalInfo loc =
                new PostalInfo("loc", "Джон", null, List.of("ул. 1"), "Алматы", null, null, "KZ");
        PostalInfo intType = new PostalInfo("int", "J", null, List.of(), "A", null, null, "KZ");
        PostalInfo noAddress = new PostalInfo("loc", "J", null, null, null, null, null, null);

        assertEquals(loc, valid().localPostalInfo(loc).build().localPostalInfo());
        assertThrows(
                IllegalArgumentException.class, () -> valid().localPostalInfo(intType).build());
        assertThrows(
                IllegalArgumentException.class, () -> valid().localPostalInfo(noAddress).build());
    }

    @Test
    void residenceDetailsFollowTheProfileRules() {
        ResidenceDetails residence = new ResidenceDetails("kz", "iin", "123456789012");

        IllegalArgumentException refused =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> valid().residenceDetails(residence).build());
        assertEquals("Selected profile does not support residenceDetails", refused.getMessage());

        ContactRules required = new ContactRules(true, true);
        var builder =
                new ContactCreate.Builder(PROFILE, required)
                        .id("contact-01")
                        .name("N")
                        .city("C")
                        .country("KZ")
                        .email("a@b.kz")
                        .authInfo("pw");
        assertThrows(IllegalArgumentException.class, builder::build);
        assertEquals(residence, builder.residenceDetails(residence).build().residenceDetails());
        assertThrows(IllegalArgumentException.class, () -> new ContactRules(false, true));
    }

    @Test
    void residenceDetailsAreNormalisedAndMaskedInToString() {
        ResidenceDetails residence = new ResidenceDetails(" kz ", "iin", " 123456789012 ");

        assertEquals("KZ", residence.country());
        assertEquals("IIN", residence.externalIdType());
        assertEquals("123456789012", residence.externalIdValue());
        assertFalse(residence.toString().contains("123456789012"), residence.toString());
        assertThrows(IllegalArgumentException.class, () -> new ResidenceDetails("KAZ", "IIN", "1"));
    }

    @Test
    void toStringHidesAuthInfo() {
        String text = valid().build().toString();

        assertFalse(text.contains("contact-pw"), text);
        assertTrue(text.contains("authInfo=***"), text);
    }

    @Test
    void discloseNeedsFieldsAndAcceptsShortNames() {
        Disclose disclose = new Disclose(false, EnumSet.of(Disclose.Field.VOICE));

        assertEquals(Set.of(Disclose.Field.VOICE), disclose.fields());
        assertThrows(IllegalArgumentException.class, () -> new Disclose(true, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new Disclose(true, null));
        assertEquals(Disclose.Field.NAME_INT, Disclose.Field.parse("name"));
        assertEquals(Disclose.Field.ADDR_LOC, Disclose.Field.parse(" addr:loc "));
        assertEquals(Disclose.Field.EMAIL, Disclose.Field.parse("Email"));
        assertEquals("org", Disclose.Field.ORG_LOC.element());
        assertEquals("loc", Disclose.Field.ORG_LOC.type());
        assertNull(Disclose.Field.FAX.type());
        assertThrows(IllegalArgumentException.class, () -> Disclose.Field.parse("phone"));
    }

    @Test
    void postalInfoValidation() {
        PostalInfo nameOnly = new PostalInfo("int", "Name", null, null, null, null, null, null);
        assertFalse(nameOnly.hasAddress());
        assertTrue(new PostalInfo("loc", null, null, List.of(), "City", "", "", "kz").hasAddress());
        assertThrows(
                IllegalArgumentException.class,
                () -> new PostalInfo("other", "N", null, null, null, null, null, null));
        // Any address part requires city and country.
        assertThrows(
                IllegalArgumentException.class,
                () -> new PostalInfo("int", "N", null, List.of("street"), null, null, null, "KZ"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new PostalInfo(
                                "int",
                                "N",
                                null,
                                List.of("1", "2", "3", "4"),
                                "C",
                                null,
                                null,
                                "KZ"));
    }

    @Test
    void contactReferenceNormalisesTheType() {
        assertEquals("billing", new ContactReference(" Billing ", "bill-1").type());
        assertThrows(IllegalArgumentException.class, () -> new ContactReference("owner", "abc"));
        assertThrows(IllegalArgumentException.class, () -> new ContactReference("tech", "x"));
    }
}
