package kz.newt.eppclient.spec.v20250101;

import kz.newt.eppclient.EppSpecification;

/** Команда contact:info для версии KAZNIC_2025_01_01. */
public final class ContactInfo extends kz.newt.eppclient.command.ContactInfo {
    private ContactInfo(Builder builder) {
        super(builder);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2025_01_01;
    }

    /** Создаётся фабрикой {@link KazNicCommandFactory}. */
    public static final class Builder
            extends kz.newt.eppclient.command.ContactInfo.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ContactInfo build() {
            return new ContactInfo(this);
        }
    }
}
