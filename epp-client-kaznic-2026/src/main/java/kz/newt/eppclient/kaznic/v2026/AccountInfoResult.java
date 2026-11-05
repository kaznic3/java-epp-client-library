package kz.newt.eppclient.kaznic.v2026;

import java.math.BigDecimal;
import java.util.List;

/**
 * account:infData; amounts are null when the element was not requested or not returned.
 *
 * @param balance registrar balance on the account
 * @param creditLimit credit the registry allows beyond the balance
 * @param lockedAmount total amount held for registrations still being executed
 * @param lockedDomains per-domain breakdown of the locked amount; empty when not returned
 */
public record AccountInfoResult(
        BigDecimal balance,
        BigDecimal creditLimit,
        BigDecimal lockedAmount,
        List<LockedDomain> lockedDomains) {
    /** Copies the locked domains, treating a null list as empty. */
    public AccountInfoResult {
        lockedDomains = lockedDomains == null ? List.of() : List.copyOf(lockedDomains);
    }

    /**
     * One domain under an executed registration and the amount locked for it.
     *
     * @param domain domain name the amount is locked for
     * @param period registration period of that operation as the registry reports it; null when
     *     absent
     * @param amount amount locked for the domain; null when absent
     */
    public record LockedDomain(String domain, Integer period, BigDecimal amount) {}
}
