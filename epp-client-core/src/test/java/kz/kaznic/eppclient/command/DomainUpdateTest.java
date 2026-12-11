package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;

/** RFC 5731 domain:update: at least one change, client statuses only, consistent ns form. */
class DomainUpdateTest {
    private static final Profile PROFILE = TestProfile.DEFAULT;

    private static DomainUpdate.Builder named() {
        return new DomainUpdate.Builder(PROFILE).name("example.kz");
    }

    @Test
    void updateWithoutChangesIsRejected() {
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> named().build());

        assertEquals("domain:update has no changes", failure.getMessage());
    }

    @Test
    void eachKindOfChangeIsEnough() {
        named().addNameserver("ns1.example.kz").build();
        named().removeNameserver("ns1.example.kz").build();
        named().addContact("tech", "tech-1").build();
        named().removeContact("admin", "adm-1").build();
        named().addStatus("clientHold").build();
        named().removeStatus("clientUpdateProhibited").build();
        named().registrant("reg-002").build();
        named().authInfo("new-auth").build();
        named().extension(RgpRestore.request()).build();
    }

    @Test
    void changesAreNormalised() {
        DomainUpdate update =
                named().addNameserver("NS1.EXAMPLE.KZ")
                        .removeNameserver("ns2.example.kz")
                        .addStatus("clientTransferProhibited")
                        .registrant(" reg-002 ")
                        .build();

        assertEquals(List.of("ns1.example.kz"), update.addNameservers());
        assertEquals(List.of("ns2.example.kz"), update.removeNameservers());
        assertEquals(List.of("clientTransferProhibited"), update.addStatuses());
        assertEquals("reg-002", update.registrant());
        assertEquals("", update.authInfo());
    }

    @Test
    void serverStatusesCannotBeSetByTheClient() {
        assertThrows(IllegalArgumentException.class, () -> named().addStatus("serverHold"));
        assertThrows(IllegalArgumentException.class, () -> named().removeStatus("ok"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new DomainUpdate(
                                PROFILE,
                                "example.kz",
                                List.of(),
                                List.of(),
                                List.of(),
                                List.of(),
                                List.of("pendingDelete"),
                                List.of(),
                                "",
                                ""));
    }

    @Test
    void hostObjectsAndAttributesCannotBeMixedWithinAChangeSet() {
        DomainHostAttribute attribute = new DomainHostAttribute("ns9.example.kz", List.of());

        assertThrows(
                IllegalArgumentException.class,
                () -> named().addNameserver("ns1.example.kz").addHostAttribute(attribute).build());
        // Different change sets may use different forms.
        named().removeNameserver("ns1.example.kz").addHostAttribute(attribute).build();
    }

    @Test
    void toStringHidesAuthInfo() {
        assertFalse(named().authInfo("auth-secret").build().toString().contains("auth-secret"));
    }
}
