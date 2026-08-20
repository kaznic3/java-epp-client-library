package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Запрос статуса или изменение заявки на трансфер домена. */
public final class DomainTransfer implements EppCommand<EppResponses.DomainTransfer> {
    private final EppSpecification specification;
    private final DomainTransferOperation transferOperation;
    private final String name;
    private final DomainPeriod period;
    private final String authInfo;

    private DomainTransfer(Builder builder) {
        specification = builder.specification();
        transferOperation =
                Objects.requireNonNull(builder.transferOperation, "domain transfer operation");
        name = required(builder.name, "domain name");
        period = builder.period;
        authInfo = required(builder.authInfo, "domain authInfo");
        if (period != null && transferOperation != DomainTransferOperation.REQUEST) {
            throw new IllegalArgumentException(
                    "Domain transfer period is allowed only for request");
        }
    }

    @Override
    public String operation() {
        return "domain:transfer:" + transferOperation.value();
    }

    public DomainTransferOperation transferOperation() {
        return transferOperation;
    }

    public String name() {
        return name;
    }

    public DomainPeriod period() {
        return period;
    }

    public String authInfo() {
        return authInfo;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private DomainTransferOperation transferOperation;
        private String name;
        private DomainPeriod period;
        private String authInfo;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder operation(DomainTransferOperation value) {
            transferOperation = value;
            return this;
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder period(DomainPeriod value) {
            period = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public DomainTransfer build() {
            return new DomainTransfer(this);
        }
    }
}
