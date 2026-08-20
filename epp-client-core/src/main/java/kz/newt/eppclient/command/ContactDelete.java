package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.contactId;

import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/**
 * Базовые данные contact:delete, общие для всех версий спецификации. По RFC 5733 команда содержит
 * только идентификатор контакта.
 */
public final class ContactDelete implements EppCommand<EppResponses.ContactDelete> {
    private final EppSpecification specification;
    private final String id;

    private ContactDelete(Builder builder) {
        specification = builder.specification();
        id = contactId(builder.id);
    }

    @Override
    public String operation() {
        return "contact:delete";
    }

    public String id() {
        return id;
    }

    /**
     * Базовый класс строителя (Builder); см. {@link ContactCreate.Builder}. Экземпляры строителей
     * создаются через {@link kz.newt.eppclient.EppCommandFactory}.
     */
    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String id;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public ContactDelete build() {
            return new ContactDelete(this);
        }
    }
}
