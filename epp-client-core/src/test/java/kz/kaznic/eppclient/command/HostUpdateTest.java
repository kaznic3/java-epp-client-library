package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RFC 5732 host commands and their address literals. */
class HostUpdateTest {
    private static final Profile PROFILE = TestProfile.DEFAULT;

    @Test
    void updateWithoutChangesIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new HostUpdate.Builder(PROFILE).name("ns1.example.kz").newName(" ").build());
    }

    @Test
    void renameAndAddressChangesAreNormalised() {
        HostUpdate update =
                new HostUpdate.Builder(PROFILE)
                        .name("NS1.example.kz")
                        .addAddress("192.0.2.1", "v4")
                        .removeAddress("2001:db8::1", "v6")
                        .addStatus("clientUpdateProhibited")
                        .newName("NS2.Example.KZ")
                        .build();

        assertEquals("ns1.example.kz", update.name());
        assertEquals("ns2.example.kz", update.newName());
        assertEquals(List.of(new HostAddress("192.0.2.1", "v4")), update.addAddresses());
        assertThrows(
                IllegalArgumentException.class,
                () -> new HostUpdate.Builder(PROFILE).addStatus("clientHold"));
    }

    @Test
    void hostCreateKeepsAddresses() {
        HostCreate create =
                new HostCreate.Builder(PROFILE)
                        .name("ns1.example.kz")
                        .address("198.51.100.7", "v4")
                        .build();

        assertEquals("host:create", create.operation());
        assertEquals(1, create.addresses().size());
    }

    @ParameterizedTest
    @CsvSource({
        "0.0.0.0, v4",
        "255.255.255.255, v4",
        "192.0.2.1, v4",
        "2001:db8::1, v6",
        "::1, v6"
    })
    void validAddressesAreAccepted(String address, String version) {
        assertEquals(address, new HostAddress(" " + address + " ", version).address());
    }

    @ParameterizedTest
    @CsvSource({
        "256.0.0.1, v4",
        "01.2.3.4, v4",
        "1.2.3, v4",
        "2001:db8::1, v4",
        "192.0.2.1, v6",
        "fe80::1%eth0, v6",
        "2001:db8:::1, v6",
        "192.0.2.1, v5"
    })
    void invalidAddressesAreRejected(String address, String version) {
        assertThrows(IllegalArgumentException.class, () -> new HostAddress(address, version));
    }
}
