package kz.newt.eppclient.command;

import java.util.Objects;

/** Период регистрации или продления домена. */
public record DomainPeriod(int value, DomainPeriodUnit unit) {
    public DomainPeriod {
        if (value < 1 || value > 99) {
            throw new IllegalArgumentException("Domain period must be between 1 and 99");
        }
        unit = Objects.requireNonNull(unit, "domain period unit");
    }

    public static DomainPeriod years(int value) {
        return new DomainPeriod(value, DomainPeriodUnit.YEARS);
    }
}
