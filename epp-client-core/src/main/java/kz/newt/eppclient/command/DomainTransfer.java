package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;
import kz.newt.eppclient.response.EppResponses;

/** Запрос статуса или изменение заявки на трансфер домена. */
public abstract non-sealed class DomainTransfer implements EppCommand<EppResponses.DomainTransfer> {
    private final DomainTransferOperation transferOperation;
    private final String name;
    private final DomainPeriod period;
    private final String authInfo;

    protected DomainTransfer(Builder<?> builder) {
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
    public final String operation() {
        return "domain:transfer:" + transferOperation.value();
    }

    public final DomainTransferOperation transferOperation() {
        return transferOperation;
    }

    public final String name() {
        return name;
    }

    public final DomainPeriod period() {
        return period;
    }

    public final String authInfo() {
        return authInfo;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private DomainTransferOperation transferOperation;
        private String name;
        private DomainPeriod period;
        private String authInfo;

        protected Builder() {}

        public final B operation(DomainTransferOperation value) {
            transferOperation = value;
            return self();
        }

        public final B name(String value) {
            name = value;
            return self();
        }

        public final B period(DomainPeriod value) {
            period = value;
            return self();
        }

        public final B authInfo(String value) {
            authInfo = value;
            return self();
        }

        protected abstract B self();

        public abstract DomainTransfer build();
    }
}
