package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** RFC 5731 domain:create rules enforced before anything is sent. */
class DomainCreateTest {
    private static final Profile PROFILE = TestProfile.DEFAULT;

    private static DomainCreate.Builder valid() {
        return new DomainCreate.Builder(PROFILE).name("Example.KZ").authInfo("auth-pass");
    }

    @Test
    void minimalCreateIsNormalised() {
        DomainCreate create = valid().build();

        assertEquals("example.kz", create.name());
        assertEquals("y", create.periodUnit());
        assertNull(create.years());
        assertEquals("", create.registrant());
        assertEquals(List.of(), create.nameservers());
        assertEquals("domain:create", create.operation());
        assertEquals(PROFILE, create.profile());
    }

    @Test
    void fullCreateKeepsItsParts() {
        DomainCreate create =
                valid().years(2)
                        .nameserver("NS1.Example.kz")
                        .nameserver("ns2.example.kz")
                        .registrant(" reg-001 ")
                        .contact("ADMIN", "adm-001")
                        .contact("tech", "tech-001")
                        .build();

        assertEquals(2, create.years());
        assertEquals(List.of("ns1.example.kz", "ns2.example.kz"), create.nameservers());
        assertEquals("reg-001", create.registrant());
        assertEquals(
                List.of(
                        new ContactReference("admin", "adm-001"),
                        new ContactReference("tech", "tech-001")),
                create.contacts());
    }

    @Test
    void monthsSwitchThePeriodUnit() {
        DomainCreate create = valid().months(6).build();

        assertEquals(6, create.years());
        assertEquals("m", create.periodUnit());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 100})
    void periodMustBeOneToNinetyNine(int years) {
        assertThrows(IllegalArgumentException.class, () -> valid().years(years).build());
    }

    @Test
    void periodUnitMustBeYearsOrMonths() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new DomainCreate(
                                PROFILE,
                                "example.kz",
                                1,
                                List.of(),
                                "",
                                List.of(),
                                "pw",
                                "d",
                                List.of()));
    }

    @Test
    void authInfoIsRequired() {
        assertThrows(IllegalArgumentException.class, () -> valid().authInfo(null).build());
        assertThrows(IllegalArgumentException.class, () -> valid().authInfo("  ").build());
    }

    @Test
    void duplicateNameserversAreRejectedAfterNormalisation() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                valid().nameserver("ns1.example.kz")
                                        .nameserver("NS1.EXAMPLE.KZ")
                                        .build());

        assertEquals("Duplicate nameserver", failure.getMessage());
    }

    @Test
    void hostObjectsAndHostAttributesCannotBeMixed() {
        DomainHostAttribute attribute =
                new DomainHostAttribute(
                        "ns1.example.kz", List.of(new HostAddress("192.0.2.1", "v4")));

        assertThrows(
                IllegalArgumentException.class,
                () -> valid().nameserver("ns2.example.kz").hostAttribute(attribute).build());
        assertEquals(List.of(attribute), valid().hostAttribute(attribute).build().hostAttributes());
        assertThrows(
                IllegalArgumentException.class,
                () -> valid().hostAttribute(attribute).hostAttribute(attribute).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "seventeen-chars-x", "has space"})
    void registrantMustBeAClientIdentifier(String registrant) {
        assertThrows(IllegalArgumentException.class, () -> valid().registrant(registrant).build());
    }

    @Test
    void invalidContactTypeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> valid().contact("owner", "abc-1"));
    }

    @Test
    void nameIsRequiredAndValidated() {
        assertThrows(IllegalArgumentException.class, () -> valid().name(null).build());
        assertThrows(IllegalArgumentException.class, () -> valid().name("bad_name.kz").build());
    }

    @Test
    void profileIsRequired() {
        assertThrows(NullPointerException.class, () -> new DomainCreate.Builder(null));
    }

    @Test
    void toStringHidesAuthInfo() {
        String text = valid().build().toString();

        assertFalse(text.contains("auth-pass"), text);
        assertTrue(text.contains("authInfo=***"), text);
    }

    @Test
    void listsAreImmutable() {
        DomainCreate create = valid().nameserver("ns1.example.kz").build();

        assertThrows(UnsupportedOperationException.class, () -> create.nameservers().clear());
        assertThrows(UnsupportedOperationException.class, () -> create.extensions().clear());
    }
}
