package kz.newt.eppclient.spec.v20250101;

import kz.newt.eppclient.EppSpecification;

/**
 * Команда contact:update для версии KAZNIC_2025_01_01: содержит базовый набор полей.
 */
public final class ContactUpdate extends kz.newt.eppclient.command.ContactUpdate {
    private ContactUpdate(Builder builder) {
        super(builder);
        if (postalInfos().stream().anyMatch(postal -> postal.name() == null)) {
            throw new IllegalArgumentException(
                    "Each contact postal block requires a name for specification 2025-01-01");
        }
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2025_01_01;
    }

    /** тут реализовано {@link KazNicCommandFactory}. */
    public static final class Builder extends kz.newt.eppclient.command.ContactUpdate.Builder<Builder> {
        Builder() {
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ContactUpdate build() {
            return new ContactUpdate(this);
        }
    }
}
