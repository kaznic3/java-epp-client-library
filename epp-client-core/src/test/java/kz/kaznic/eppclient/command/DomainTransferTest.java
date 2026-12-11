package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.testing.TestProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Transfer, renew and poll argument rules from RFC 5730, 5731 and 5733. */
class DomainTransferTest {
    private static final Profile PROFILE = TestProfile.DEFAULT;

    @Test
    void transferRequestNeedsAuthInfo() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new DomainTransfer(PROFILE, TransferAction.REQUEST, "example.kz", " ", null));
        DomainTransfer request =
                new DomainTransfer(PROFILE, TransferAction.REQUEST, "example.kz", "transfer-pw", 1);
        assertEquals(1, request.years());
        assertEquals("", request.authInfoRoid());
        assertFalse(request.toString().contains("transfer-pw"), request.toString());
    }

    @ParameterizedTest
    @EnumSource(
            value = TransferAction.class,
            names = {"QUERY", "CANCEL", "APPROVE", "REJECT"})
    void otherActionsNeedNoAuthInfoButRefuseAPeriod(TransferAction action) {
        assertEquals(
                "example.kz", new DomainTransfer(PROFILE, action, "example.kz", null, null).name());
        assertThrows(
                IllegalArgumentException.class,
                () -> new DomainTransfer(PROFILE, action, "example.kz", "pw", 1));
    }

    @Test
    void roidRequiresAuthInfoAndPeriodIsBounded() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new DomainTransfer(
                                PROFILE, TransferAction.QUERY, "example.kz", "", null, "R-1"));
        assertThrows(
                IllegalArgumentException.class,
                () -> new DomainTransfer(PROFILE, TransferAction.REQUEST, "example.kz", "pw", 100));
        assertThrows(
                NullPointerException.class,
                () -> new DomainTransfer(PROFILE, null, "example.kz", "pw", null));
    }

    @Test
    void wireNamesAreLowerCase() {
        for (TransferAction action : TransferAction.values())
            assertEquals(action.name().toLowerCase(java.util.Locale.ROOT), action.wire());
    }

    @Test
    void contactTransferRequestNeedsAuthInfo() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ContactTransfer(PROFILE, TransferAction.REQUEST, "contact-1", null));
        ContactTransfer query =
                new ContactTransfer(PROFILE, TransferAction.QUERY, "contact-1", null);
        assertEquals("", query.authInfo());
        assertFalse(
                new ContactTransfer(PROFILE, TransferAction.REQUEST, "contact-1", "c-secret")
                        .toString()
                        .contains("c-secret"));
    }

    @Test
    void renewNeedsTheCurrentExpiryAndABoundedPeriod() {
        DomainRenew renew =
                new DomainRenew.Builder(PROFILE)
                        .name("example.kz")
                        .currentExpiration(LocalDate.of(2027, 1, 2))
                        .years(1)
                        .build();
        assertEquals("domain:renew", renew.operation());
        assertThrows(
                NullPointerException.class,
                () -> new DomainRenew.Builder(PROFILE).name("example.kz").build());
        assertThrows(
                IllegalArgumentException.class,
                () -> new DomainRenew(PROFILE, "example.kz", LocalDate.of(2027, 1, 2), 0));
    }

    @Test
    void pollAckNeedsAMessageIdAndRequestRefusesOne() {
        Poll ack = new Poll.Builder(PROFILE).acknowledge(" 42 ").build();
        assertEquals("42", ack.messageId());
        assertEquals("session:poll", ack.operation());
        assertEquals("", new Poll.Builder(PROFILE).request().build().messageId());
        assertThrows(IllegalArgumentException.class, () -> new Poll(PROFILE, true, " "));
        assertThrows(IllegalArgumentException.class, () -> new Poll(PROFILE, false, "42"));
    }

    @Test
    void rgpRestoreReportRules() {
        var deleted = java.time.Instant.parse("2026-01-01T00:00:00Z");
        var restored = java.time.Instant.parse("2026-01-02T00:00:00Z");
        RgpRestore.Report report =
                new RgpRestore.Report(
                        "pre", "post", deleted, restored, "mistake", java.util.List.of("s1"), null);

        assertEquals("", report.other());
        assertEquals(RgpRestore.Operation.REPORT, RgpRestore.report(report).operation());
        assertEquals("request", RgpRestore.request().operation().wire());
        assertThrows(
                IllegalArgumentException.class,
                () -> new RgpRestore(RgpRestore.Operation.REQUEST, report));
        assertThrows(
                IllegalArgumentException.class,
                () -> new RgpRestore(RgpRestore.Operation.REPORT, null));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new RgpRestore.Report(
                                "pre", "post", deleted, restored, "r", java.util.List.of(), null));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new RgpRestore.Report(
                                "pre",
                                "post",
                                deleted,
                                restored,
                                "r",
                                java.util.List.of("1", "2", "3"),
                                null));
    }

    @Test
    void factoryDeclaresTheOperationsItBuilds() {
        var factory = new DefaultEppCommandFactory(PROFILE, ContactRules.standard());

        assertEquals(19, factory.supportedOperations().size());
        assertEquals(PROFILE, factory.domainInfo().name("example.kz").build().profile());
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                factory.validate(
                                        new ContactCreate.Builder(PROFILE, ContactRules.standard())
                                                .id("contact-1")
                                                .organization("Org only")
                                                .city("C")
                                                .country("KZ")
                                                .email("a@b.kz")
                                                .authInfo("pw")
                                                .build()));
        assertEquals("contact name is required (RFC 5733 postalInfo)", failure.getMessage());
    }
}
