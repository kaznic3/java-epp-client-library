package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.time.LocalDate;
import java.util.Objects;
import kz.newt.eppclient.response.EppResponses;

/** Продление срока регистрации домена. */
public abstract non-sealed class DomainRenew implements EppCommand<EppResponses.DomainRenew> {
    private final String name;
    private final LocalDate currentExpirationDate;
    private final DomainPeriod period;

    protected DomainRenew(Builder<?> builder) {
        name = required(builder.name, "domain name");
        currentExpirationDate =
                Objects.requireNonNull(builder.currentExpirationDate, "current expiration date");
        period = builder.period;
    }

    @Override
    public final String operation() {
        return "domain:renew";
    }

    public final String name() {
        return name;
    }

    public final LocalDate currentExpirationDate() {
        return currentExpirationDate;
    }

    public final DomainPeriod period() {
        return period;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private String name;
        private LocalDate currentExpirationDate;
        private DomainPeriod period;

        protected Builder() {}

        public final B name(String value) {
            name = value;
            return self();
        }

        public final B currentExpirationDate(LocalDate value) {
            currentExpirationDate = value;
            return self();
        }

        public final B period(DomainPeriod value) {
            period = value;
            return self();
        }

        protected abstract B self();

        public abstract DomainRenew build();
    }
}
