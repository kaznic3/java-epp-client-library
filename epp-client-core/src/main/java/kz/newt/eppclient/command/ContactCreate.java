package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.contactId;
import static kz.newt.eppclient.command.EppValidation.optional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/**
 * Базовые данные {@code contact:create}, общие для профилей KazNIC.
 *
 * <p>Модель покрывает контактное отображение RFC 5733: один или два уникальных почтовых блока
 * {@code int}/{@code loc}, телефонные extension-атрибуты и настройки раскрытия данных. Профиль
 * спецификации добавляет серверные ограничения и расширения KazNIC.
 */
public abstract non-sealed class ContactCreate implements EppCommand<EppResponses.ContactCreate> {
    private final EppSpecification specification;
    private final String id;
    private final List<PostalInfo> postalInfos;
    private final String email;
    private final ContactPhone voice;
    private final ContactPhone fax;
    private final ContactAuthInfo authInfo;
    private final ContactDisclosure disclosure;

    protected ContactCreate(Builder<?> builder) {
        specification = builder.specification();
        id = contactId(builder.id);
        postalInfos = validatedPostalInfos(builder.postalInfos);
        email = EppValidation.email(builder.email);
        voice = builder.voice;
        fax = builder.fax;
        authInfo = builder.authInfo == null ? null : builder.authInfo;
        if (authInfo == null) throw new IllegalArgumentException("Enter contact password");
        disclosure = builder.disclosure;
    }

    @Override
    public final String operation() {
        return "contact:create";
    }

    public final String id() {
        return id;
    }

    /** Первый почтовый блок для совместимости с API до поддержки {@code loc}. */
    public final PostalInfo postalInfo() {
        return postalInfos.getFirst();
    }

    public final List<PostalInfo> postalInfos() {
        return postalInfos;
    }

    public final String email() {
        return email;
    }

    public final String voice() {
        return voice == null ? null : voice.number();
    }

    public final ContactPhone voicePhone() {
        return voice;
    }

    public final String fax() {
        return fax == null ? null : fax.number();
    }

    public final ContactPhone faxPhone() {
        return fax;
    }

    public final String authInfo() {
        return authInfo.password();
    }

    public final ContactAuthInfo authInfoData() {
        return authInfo;
    }

    public final ContactDisclosure disclosure() {
        return disclosure;
    }

    private static List<PostalInfo> validatedPostalInfos(List<PostalInfo> values) {
        if (values.isEmpty()) {
            throw new IllegalArgumentException("Enter contact postal info");
        }
        if (values.size() > 2) {
            throw new IllegalArgumentException("Contact create accepts at most two postal blocks");
        }
        EnumSet<ContactPostalType> types = EnumSet.noneOf(ContactPostalType.class);
        for (PostalInfo value : values) {
            Objects.requireNonNull(value, "postal info");
            if (!types.add(value.type())) {
                throw new IllegalArgumentException(
                        "Duplicate contact postal type: " + value.type().value());
            }
        }
        return List.copyOf(values);
    }

    @Override
    public final EppSpecification specification() {
        return specification;
    }

    public abstract static class Builder<B extends Builder<B>> extends EppCommandBuilder<B> {
        private String id;
        private final List<PostalInfo> postalInfos = new ArrayList<>();
        private String email;
        private ContactPhone voice;
        private ContactPhone fax;
        private ContactAuthInfo authInfo;
        private ContactDisclosure disclosure;

        protected Builder(EppSpecification specification) {
            super(specification);
        }

        public final B id(String value) {
            id = value;
            return self();
        }

        /** Заменяет все почтовые блоки одним значением. */
        public final B postalInfo(PostalInfo value) {
            postalInfos.clear();
            if (value != null) postalInfos.add(value);
            return self();
        }

        public final B addPostalInfo(PostalInfo value) {
            postalInfos.add(Objects.requireNonNull(value, "postal info"));
            return self();
        }

        public final B email(String value) {
            email = value;
            return self();
        }

        public final B voice(String value) {
            voice = optional(value) == null ? null : new ContactPhone(value);
            return self();
        }

        public final B voice(String number, String extension) {
            voice = new ContactPhone(number, extension);
            return self();
        }

        public final B voice(ContactPhone value) {
            voice = value;
            return self();
        }

        public final B fax(String value) {
            fax = optional(value) == null ? null : new ContactPhone(value);
            return self();
        }

        public final B fax(String number, String extension) {
            fax = new ContactPhone(number, extension);
            return self();
        }

        public final B fax(ContactPhone value) {
            fax = value;
            return self();
        }

        public final B authInfo(String value) {
            authInfo = optional(value) == null ? null : new ContactAuthInfo(value);
            return self();
        }

        public final B authInfo(String password, String roid) {
            authInfo = new ContactAuthInfo(password, roid);
            return self();
        }

        public final B authInfo(ContactAuthInfo value) {
            authInfo = value;
            return self();
        }

        public final B disclosure(ContactDisclosure value) {
            disclosure = value;
            return self();
        }

        public abstract ContactCreate build();
    }
}
