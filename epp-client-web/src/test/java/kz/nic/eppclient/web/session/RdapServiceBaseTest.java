package kz.nic.eppclient.web.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.URI;
import kz.nic.rdap.PublicDomainLookup;
import org.junit.jupiter.api.Test;

class RdapServiceBaseTest {
    @Test
    void kazakhstanNamesGoToTheRegistryRdapWhenNoAddressIsTyped() {
        assertEquals(
                PublicDomainLookup.DEFAULT_BASE,
                RegistryLookups.serviceBase("domain", "edu-verify-2611.edu.kz", ""));
        assertEquals(
                PublicDomainLookup.DEFAULT_BASE,
                RegistryLookups.serviceBase("domain", "пример.қаз", null));
        assertEquals(
                PublicDomainLookup.DEFAULT_BASE,
                RegistryLookups.serviceBase("nameserver", "ns1.nic.kz", "  "));
    }

    @Test
    void otherZonesInvalidNamesAndSearchesKeepTheIanaBootstrap() {
        assertNull(RegistryLookups.serviceBase("domain", "example.com", ""));
        assertNull(RegistryLookups.serviceBase("nameserver", "ns1.example.org", ""));
        assertNull(RegistryLookups.serviceBase("domain", "not a name", ""));
        assertNull(RegistryLookups.serviceBase("entity", "example.kz", ""));
    }

    @Test
    void aTypedAddressAlwaysWins() {
        assertEquals(
                URI.create("https://rdap.example.net/"),
                RegistryLookups.serviceBase("domain", "example.kz", " https://rdap.example.net/ "));
    }
}
