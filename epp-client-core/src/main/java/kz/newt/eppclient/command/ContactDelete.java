package kz.newt.eppclient.command;

import kz.newt.eppclient.response.EppResponses;

import static kz.newt.eppclient.command.EppValidation.contactId;

/**
 * Базовые данные contact:delete, общие для всех версий спецификации.
 * По RFC 5733 команда содержит только идентификатор контакта.
 */
public non-sealed abstract class ContactDelete implements EppCommand<EppResponses.ContactDelete> {
    private final String id;

    protected ContactDelete(Builder<?> builder) {
        id = contactId(builder.id);
    }

    @Override
    public final String operation() {
        return "contact:delete";
    }

    public final String id() {
        return id;
    }

    /**
     * Базовый класс строителя (Builder); см. {@link ContactCreate.Builder}.
     * Экземпляры строителей создаются через {@link kz.newt.eppclient.EppCommandFactory}.
     */
    public abstract static class Builder<B extends Builder<B>> {
        private String id;

        protected Builder() {
        }

        public final B id(String value) {
            id = value;
            return self();
        }

        protected abstract B self();

        public abstract ContactDelete build();
    }
}
