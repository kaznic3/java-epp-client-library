package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import kz.kaznic.eppclient.command.DomainHostAttribute;
import kz.kaznic.eppclient.command.HostAddress;
import org.junit.jupiter.api.Test;

/** The .KZ rule of at least two distinct nameservers in a nonempty delegation. */
class KzDelegationTest {
    private final CommandFactory commands = new Profile().commands();

    @Test
    void namesCombineHostObjectsAndAttributesWithoutAddressDuplicates() {
        var attribute =
                new DomainHostAttribute(
                        "NS2.example.kz",
                        List.of(
                                new HostAddress("192.0.2.1", "v4"),
                                new HostAddress("2001:db8::1", "v6")));

        Set<String> names =
                Delegation.names(List.of("ns1.example.kz", "NS1.EXAMPLE.KZ"), List.of(attribute));

        assertEquals(Set.of("ns1.example.kz", "ns2.example.kz"), names);
    }

    @Test
    void oneDistinctNameserverIsRejectedButNoneOrTwoAreAccepted() {
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> Delegation.validate(List.of("ns1.example.kz", "NS1.example.kz")));

        assertTrue(failure.getMessage().contains("два разных NS"), failure.getMessage());
        assertDoesNotThrow(() -> Delegation.validate(List.of()));
        assertDoesNotThrow(() -> Delegation.validate(List.of("ns1.example.kz", "ns2.example.kz")));
    }

    @Test
    void resultingSetAfterAnUpdateIsChecked() {
        List<String> current = List.of("ns1.example.kz", "ns2.example.kz");
        var replace =
                commands.domainUpdate()
                        .name("example.kz")
                        .removeNameserver("ns2.example.kz")
                        .addNameserver("ns3.example.kz")
                        .build();
        var shrink =
                commands.domainUpdate()
                        .name("example.kz")
                        .removeNameserver("ns2.example.kz")
                        .build();
        var clear =
                commands.domainUpdate()
                        .name("example.kz")
                        .removeNameserver("ns1.example.kz")
                        .removeNameserver("NS2.example.kz")
                        .build();

        assertEquals(
                Set.of("ns1.example.kz", "ns3.example.kz"),
                Delegation.afterUpdate(current, replace));
        assertThrows(IllegalArgumentException.class, () -> Delegation.afterUpdate(current, shrink));
        assertEquals(Set.of(), Delegation.afterUpdate(current, clear));
    }

    @Test
    void invalidNameserverIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Delegation.validate(List.of("not a host", "ns1.example.kz")));
    }
}
