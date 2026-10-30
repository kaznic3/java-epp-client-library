package kz.newt.eppclient.kaznic.v2026;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.xml.EppWire;

/** Wire mapping for the KazNIC account query and its monetary response fields. */
final class AccountInfoXml {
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

    private static BigDecimal amount(String value) throws EppClientException {
        if (value == null || value.isBlank()) return null;
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            throw new EppClientException("Invalid account amount " + value, exception);
        }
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
