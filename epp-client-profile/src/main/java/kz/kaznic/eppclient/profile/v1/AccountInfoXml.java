package kz.kaznic.eppclient.profile.v1;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.xml.EppWire;

/** Wire mapping for the registry account query and its monetary response fields. */
final class AccountInfoXml {
    /** Longest amount text accepted, sign and decimal point included. */
    static final int MAX_AMOUNT_LENGTH = 40;

    /** Most significant digits in an amount: those of a decimal128 number. */
    static final int MAX_AMOUNT_PRECISION = 34;

    /** Largest number of decimal places, or of trailing zeros implied by an exponent. */
    static final int MAX_AMOUNT_SCALE = 20;

    private AccountInfoXml() {}

    static AccountWire.InfoRequest encode(AccountInfo info) {
        var request = new AccountWire.InfoRequest();
        for (AccountInfo.Item item : info.items()) {
            switch (item) {
                case BALANCE -> request.balance = new EppWire.Empty();
                case CREDIT_LIMIT -> request.creditLimit = new EppWire.Empty();
                case LOCKED_AMOUNT -> request.lockedAmount = new EppWire.Empty();
                case LOCKED_DOMAINS -> request.lockedDomains = new EppWire.Empty();
            }
        }
        return request;
    }

    static AccountInfoResult decode(AccountWire.InfoData data) throws EppClientException {
        List<AccountInfoResult.LockedDomain> locked = new ArrayList<>();
        if (data.lockedDomains != null) {
            for (var domain : data.lockedDomains.values) {
                locked.add(
                        new AccountInfoResult.LockedDomain(
                                (domain.domain == null ? "" : domain.domain).trim(),
                                integer(domain.period),
                                amount(domain.amount)));
            }
        }
        return new AccountInfoResult(
                amount(data.balance), amount(data.creditLimit), amount(data.lockedAmount), locked);
    }

    /**
     * Parses a registry amount. Length, precision and scale are bounded, so that neither parsing a
     * huge digit string nor rendering a value like {@code 1E1000000000} with toPlainString can
     * exhaust time or memory.
     */
    private static BigDecimal amount(String value) throws EppClientException {
        if (value == null || value.isBlank()) return null;
        String text = value.trim();
        if (text.length() > MAX_AMOUNT_LENGTH)
            throw new EppClientException(
                    "Invalid account amount: " + text.length() + " characters");
        BigDecimal amount;
        try {
            amount = new BigDecimal(text);
        } catch (NumberFormatException exception) {
            throw new EppClientException("Invalid account amount " + text, exception);
        }
        // No Math.abs: an exponent can make the scale Integer.MIN_VALUE.
        int scale = amount.scale();
        if (amount.precision() > MAX_AMOUNT_PRECISION
                || scale > MAX_AMOUNT_SCALE
                || scale < -MAX_AMOUNT_SCALE)
            throw new EppClientException("Invalid account amount " + text);
        return amount;
    }

    private static Integer integer(String value) throws EppClientException {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            throw new EppClientException("Invalid period " + value, exception);
        }
    }
}
