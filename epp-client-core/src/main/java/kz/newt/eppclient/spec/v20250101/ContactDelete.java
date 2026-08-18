package kz.newt.eppclient.spec.v20250101;

import kz.newt.eppclient.EppSpecification;

/** Команда contact:delete для версии KAZNIC_2025_01_01. */
public final class ContactDelete extends kz.newt.eppclient.command.ContactDelete {
    private ContactDelete(Builder builder) {
        super(builder);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2025_01_01;
    }

    /** Создаётся фабрикой {@link KazNicCommandFactory}. */
    public static final class Builder
            extends kz.newt.eppclient.command.ContactDelete.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ContactDelete build() {
            return new ContactDelete(this);
        }
    }
}
