package kz.newt.eppclient.spec.v20250101;

import kz.newt.eppclient.EppSpecification;

/**
 * Команда contact:create для версии KAZNIC_2025_01_01: содержит базовые поля из RFC 5733.
 * Расширение KazNIC contact-ext в этой версии отсутствует, поэтому в строителе (builder) вообще нет
 * сеттеров для указания данных о проживании.
 */
public final class ContactCreate extends kz.newt.eppclient.command.ContactCreate {
    private ContactCreate(Builder builder) {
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

    /** Created by {@link KazNicCommandFactory}. */
    public static final class Builder
            extends kz.newt.eppclient.command.ContactCreate.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ContactCreate build() {
            return new ContactCreate(this);
        }
    }
}
