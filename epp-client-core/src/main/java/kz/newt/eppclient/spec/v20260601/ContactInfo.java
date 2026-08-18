package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppSpecification;

/**
 * Команда contact:info для версии KAZNIC_2026_06_01: запрос совпадает с 2025 годом. Отличие версии
 * только в ответе сервера: он может содержать блок contact-ext:infData с residence-данными (раздел
 * 5 contact-ext 1.0).
 */
public final class ContactInfo extends kz.newt.eppclient.command.ContactInfo {
    private ContactInfo(Builder builder) {
        super(builder);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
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
