package kz.newt.eppclient.kaznic.v2026;

import java.math.BigDecimal;
import java.util.List;

/** account:infData; amounts are null when the element was not requested or not returned. */
public record AccountInfoResult(
        BigDecimal balance,
        BigDecimal creditLimit,
        BigDecimal lockedAmount,
        List<LockedDomain> lockedDomains) {
    public AccountInfoResult {
        lockedDomains = lockedDomains == null ? List.of() : List.copyOf(lockedDomains);
    }

    /** One domain under an executed registration and the amount locked for it. */
    public record LockedDomain(String domain, Integer period, BigDecimal amount) {}
}
