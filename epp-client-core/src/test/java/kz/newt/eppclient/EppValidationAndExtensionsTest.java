package kz.newt.eppclient;

import kz.newt.eppclient.protocol.EppTemplateRenderer;
import kz.newt.eppclient.command.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@Evidence(level = Evidence.Level.UNIT_BOUNDARY, source = "RFC and KazNIC field constraints",
        section = "Negative validation boundaries only", capturedOrReviewed = "2026-08-13")
class EppValidationAndExtensionsTest {
    private final kz.newt.eppclient.spec.v20260601.KazNicCommandFactory factory =
            EppCommandFactories.kazNic2026();
    private final EppTemplateRenderer renderer = new EppTemplateRenderer();

    @Test
    void contact2026RequiresAllServerProfileFields() {
        PostalInfo complete = postal("Alice", "Example LLC");
        assertThrows(IllegalArgumentException.class, () -> factory.contactCreate().id("C-1").postalInfo(complete)
                .email("a@example.kz").voice("+7.7270000000").fax("+7.7270000001").authInfo("secret").build());
        assertThrows(IllegalArgumentException.class, () -> factory.contactCreate().id("C-1")
                .postalInfo(postal("Alice", "")).email("a@example.kz").voice("+7.7270000000")
                .fax("+7.7270000001").authInfo("secret").residenceDetails("US", "SSN", "123").build());
        assertDoesNotThrow(() -> factory.contactCreate().id("C-1").postalInfo(complete)
                .email("a@example.kz").voice("+7.7270000000").fax("+7.7270000001").authInfo("secret")
                .residenceDetails("KZ", "IIN", validId("90010130000")).build());
        assertThrows(IllegalArgumentException.class, () -> factory.contactUpdate().id("C-1")
                .postalInfo(postal("Alice", "")).build());
    }

    @Test
    void e164AndKazakhstanIdentifiersAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> factory.contactCreate().id("C-1").postalInfo(postal("A", "B"))
                .email("a@example.kz").voice("+7 727").fax("+7.7270000001").authInfo("secret")
                .residenceDetails("US", "SSN", "123").build());
        assertThrows(IllegalArgumentException.class, () -> factory.contactUpdate().id("C-1")
                .residenceDetails("KZ", "IIN", "123456789012").build());
        assertThrows(IllegalArgumentException.class, () -> factory.contactUpdate().id("C-1")
                .residenceDetails("KZ", "SSN", "123").build());
    }

    @Test
    void transfersRequireAuthInfoAndDomainPeriodOnlyOnRequest() {
        assertThrows(IllegalArgumentException.class, () -> factory.contactTransfer()
                .operation(ContactTransferOperation.QUERY).id("C-1").build());
        assertThrows(IllegalArgumentException.class, () -> factory.domainTransfer()
                .operation(DomainTransferOperation.QUERY).name("example.kz").authInfo("secret")
                .period(DomainPeriod.years(1)).build());
        assertDoesNotThrow(() -> factory.domainTransfer().operation(DomainTransferOperation.REQUEST)
                .name("example.kz").authInfo("secret").period(DomainPeriod.years(1)).build());
    }

    @Test
    void dnssecValidatesInterfacesEncodingAndOverlap() {
        DnsSecKeyData key = new DnsSecKeyData(257, 3, 12, "AQID");
        DnsSecDsData ds = new DnsSecDsData(12345, 12, 3, "AABB", key);
        assertThrows(IllegalArgumentException.class, () -> new DnsSecKeyData(257, 2, 12, "AQID"));
        assertThrows(IllegalArgumentException.class, () -> new DnsSecKeyData(257, 3, 12, "%%%"));
        assertThrows(IllegalArgumentException.class, () -> new DnsSecDsData(1, 12, 3, "ABC", null));
        assertThrows(IllegalArgumentException.class, () -> new DnsSecCreate.Builder().addDsData(ds).addKeyData(key).build());
        assertThrows(IllegalArgumentException.class, () -> new DnsSecUpdate.Builder().addDsData(ds).removeDsData(ds).build());
        DnsSecDsData sameDsWithDifferentValidationKey = new DnsSecDsData(12345, 12, 3, "AABB", null);
        assertThrows(IllegalArgumentException.class, () -> new DnsSecUpdate.Builder().addDsData(ds)
                .removeDsData(sameDsWithDifferentValidationKey).build());
        assertThrows(IllegalArgumentException.class, () -> new DnsSecUpdate.Builder().removeAll().removeDsData(ds).build());
        assertThrows(IllegalArgumentException.class, () -> new DnsSecUpdate.Builder().maxSignatureLifetime(0).build());

        DnsSecUpdate update = new DnsSecUpdate.Builder().urgent(true).removeDsData(ds)
                .addDsData(new DnsSecDsData(12346, 12, 3, "CCDD", null)).maxSignatureLifetime(604800).build();
        var command = factory.domainUpdate().name("example.kz").dnsSec(update).build();
        String xml = renderer.command(command);
        assertTrue(xml.indexOf("<secDNS:rem>") < xml.indexOf("<secDNS:add>"));
        assertTrue(xml.indexOf("<secDNS:add>") < xml.indexOf("<secDNS:chg>"));
        assertTrue(command.requiredExtensionUris().contains(EppXml.DNSSEC_EXTENSION_URI));
    }

    @Test
    void rgpReportAndExplicitClearsProduceRequiredWireShape() {
        assertThrows(IllegalArgumentException.class, () -> new RgpRestoreReport("pre", "post",
                Instant.parse("2026-06-02T00:00:00Z"), Instant.parse("2026-06-01T00:00:00Z"),
                "reason", "one", "two", null));
        var clearContact = factory.contactUpdate().id("C-1").clearVoice().clearFax().clearAuthInfo().build();
        String contactXml = renderer.command(clearContact);
        assertTrue(contactXml.contains("<contact:voice/>") && contactXml.contains("<contact:fax/>"));
        assertTrue(contactXml.contains("<contact:pw/>") || contactXml.contains("<contact:pw></contact:pw>"));

        RgpRestoreReport report = new RgpRestoreReport("pre", "post", Instant.parse("2026-06-01T00:00:00Z"),
                Instant.parse("2026-06-02T00:00:00Z"), "reason", "one", "two", "other");
        var restore = factory.domainRestoreReport().name("example.kz").report(report).build();
        String restoreXml = renderer.command(restore);
        assertTrue(restoreXml.contains("<domain:chg/>") && restoreXml.contains("op=\"report\""));
        assertEquals(2, occurrences(restoreXml, "<rgp:statement>"));
    }

    @Test
    void accountLockedDomainsAugmentsDefaultFields() {
        AccountInfo command = factory.accountInfo().includeLockedDomains().build();
        assertEquals(java.util.Set.of(AccountField.BALANCE, AccountField.CREDIT_LIMIT,
                AccountField.LOCKED_AMOUNT, AccountField.LOCKED_DOMAINS), command.fields());
        String xml = renderer.command(command);
        assertTrue(xml.contains("<account:balance/>") && xml.contains("<account:creditLimit/>")
                && xml.contains("<account:lockedAmount/>") && xml.contains("<account:lockedDomains/>"));
    }

    private static PostalInfo postal(String name, String organization) {
        return new PostalInfo.Builder().name(name).organization(organization).street("Abai 1").city("Almaty")
                .province("Almaty").postalCode("050000").country("KZ").build();
    }

    private static String validId(String firstElevenDigits) {
        int[] first = {1,2,3,4,5,6,7,8,9,10,11};
        int[] second = {3,4,5,6,7,8,9,10,11,1,2};
        int checksum = weighted(firstElevenDigits, first);
        if (checksum == 10) checksum = weighted(firstElevenDigits, second);
        if (checksum == 10) return validId("90010140000");
        return firstElevenDigits + checksum;
    }

    private static int weighted(String value, int[] weights) {
        int sum = 0;
        for (int i = 0; i < 11; i++) sum += (value.charAt(i) - '0') * weights[i];
        return sum % 11;
    }

    private static int occurrences(String value, String needle) {
        int count = 0;
        for (int at = value.indexOf(needle); at >= 0; at = value.indexOf(needle, at + needle.length())) count++;
        return count;
    }
}
