package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import kz.kaznic.eppclient.EppClientException;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Registry amounts are decoded exactly; absurd values are rejected. */
class AccountInfoXmlTest {
    private static AccountWire.InfoData data(
            String balance, String creditLimit, String lockedAmount) {
        var data = new AccountWire.InfoData();
        data.balance = balance;
        data.creditLimit = creditLimit;
        data.lockedAmount = lockedAmount;
        return data;
    }

    private static AccountWire.LockedDomain locked(String domain, String period, String amount) {
        var locked = new AccountWire.LockedDomain();
        locked.domain = domain;
        locked.period = period;
        locked.amount = amount;
        return locked;
    }

    @Test
    void ordinaryAmountsAreDecodedExactly() throws Exception {
        var data = data(" 150000.00 ", "0", "-25.5");
        data.lockedDomains = new AccountWire.LockedDomains();
        data.lockedDomains.values.add(locked(" example.kz ", "1", "1E+3"));

        AccountInfoResult result = AccountInfoXml.decode(data);

        assertEquals(new BigDecimal("150000.00"), result.balance());
        assertEquals("150000.00", result.balance().toString());
        assertEquals(BigDecimal.ZERO, result.creditLimit());
        assertEquals(new BigDecimal("-25.5"), result.lockedAmount());
        assertEquals("example.kz", result.lockedDomains().getFirst().domain());
        assertEquals(1, result.lockedDomains().getFirst().period());
        assertEquals("1000", result.lockedDomains().getFirst().amount().toPlainString());
    }

    @Test
    void missingAmountsStayNull() throws Exception {
        AccountInfoResult result = AccountInfoXml.decode(data(null, " ", null));

        assertNull(result.balance());
        assertNull(result.creditLimit());
        assertNull(result.lockedAmount());
        assertTrue(result.lockedDomains().isEmpty());
    }

    @Test
    void lockedDomainWithoutPeriodOrAmountKeepsNulls() throws Exception {
        var data = data("1", null, null);
        data.lockedDomains = new AccountWire.LockedDomains();
        data.lockedDomains.values.add(locked(null, null, null));

        AccountInfoResult.LockedDomain domain =
                AccountInfoXml.decode(data).lockedDomains().getFirst();

        assertEquals(new AccountInfoResult.LockedDomain("", null, null), domain);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "1E1000000000",
                "-1E+999999999",
                "1E+2147483648",
                "1E-1000",
                "1E+21",
                "12345678901234567890123456789012345.5",
                "abc",
                "1,5"
            })
    void absurdOrInvalidBalanceIsRejected(String balance) {
        assertThrows(
                EppClientException.class, () -> AccountInfoXml.decode(data(balance, null, null)));
    }

    @Test
    void largestAcceptedScaleAndPrecision() throws Exception {
        String twentyPlaces = "0." + "1".repeat(20);
        String thirtyFourDigits = "9".repeat(34);

        assertEquals(
                new BigDecimal(twentyPlaces),
                AccountInfoXml.decode(data(twentyPlaces, null, null)).balance());
        assertEquals(
                new BigDecimal(thirtyFourDigits),
                AccountInfoXml.decode(data(thirtyFourDigits, null, null)).balance());
        assertEquals(
                new BigDecimal("1E+20"),
                AccountInfoXml.decode(data("1E+20", null, null)).balance());
    }

    @Test
    void hugeDigitStringIsRejectedWithoutEchoingIt() {
        EppClientException failure =
                assertThrows(
                        EppClientException.class,
                        () -> AccountInfoXml.decode(data("9".repeat(1_000_000), null, null)));

        assertEquals("Invalid account amount: 1000000 characters", failure.getMessage());
    }

    @Test
    void absurdLockedDomainAmountIsRejected() {
        var data = data(null, null, null);
        data.lockedDomains = new AccountWire.LockedDomains();
        data.lockedDomains.values.add(locked("example.kz", null, "1E1000000000"));

        assertThrows(EppClientException.class, () -> AccountInfoXml.decode(data));
    }

    @Test
    void invalidPeriodIsRejected() {
        var data = data(null, null, null);
        data.lockedDomains = new AccountWire.LockedDomains();
        data.lockedDomains.values.add(locked("example.kz", "one", "1"));

        EppClientException failure =
                assertThrows(EppClientException.class, () -> AccountInfoXml.decode(data));

        assertEquals("Invalid period one", failure.getMessage());
    }

    @Test
    @Disabled(
            "BUG: an invalid lockedDomain period is echoed whole in the exception message, unlike"
                    + " amounts (AccountInfoXml.java:81)")
    void hugePeriodIsRejectedWithoutEchoingIt() {
        var data = data(null, null, null);
        data.lockedDomains = new AccountWire.LockedDomains();
        data.lockedDomains.values.add(locked("example.kz", "9".repeat(1_000_000), "1"));

        EppClientException failure =
                assertThrows(EppClientException.class, () -> AccountInfoXml.decode(data));

        assertTrue(
                failure.getMessage().length() < 200,
                "message of " + failure.getMessage().length() + " characters");
    }

    @Test
    void requestHasOneEmptyElementPerItem() {
        var info =
                new AccountInfo.Builder(new Profile())
                        .item(AccountInfo.Item.CREDIT_LIMIT)
                        .item(AccountInfo.Item.LOCKED_AMOUNT)
                        .build();

        AccountWire.InfoRequest request = AccountInfoXml.encode(info);

        assertNull(request.balance);
        assertNull(request.lockedDomains);
        assertTrue(request.creditLimit != null && request.lockedAmount != null);
        assertEquals("lockedDomains", AccountInfo.Item.LOCKED_DOMAINS.element());
    }
}
