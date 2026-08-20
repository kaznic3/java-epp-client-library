package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.time.LocalDate;
import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Продление срока регистрации домена. */
public final class DomainRenew implements EppCommand<EppResponses.DomainRenew> {
    private final EppSpecification specification;
    private final String name;
    private final LocalDate currentExpirationDate;
    private final DomainPeriod period;

    private DomainRenew(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "domain name");
        currentExpirationDate =
                Objects.requireNonNull(builder.currentExpirationDate, "current expiration date");
        period = builder.period;
    }

    @Override
    public String operation() {
        return "domain:renew";
    }

    public String name() {
        return name;
    }

    public LocalDate currentExpirationDate() {
        return currentExpirationDate;
    }

    public DomainPeriod period() {
        return period;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String name;
        private LocalDate currentExpirationDate;
        private DomainPeriod period;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder currentExpirationDate(LocalDate value) {
            currentExpirationDate = value;
            return this;
        }

        public Builder period(DomainPeriod value) {
            period = value;
            return this;
        }

        public DomainRenew build() {
            return new DomainRenew(this);
        }
    }
}
