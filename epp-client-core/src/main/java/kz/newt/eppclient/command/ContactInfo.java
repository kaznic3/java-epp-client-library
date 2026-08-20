package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.contactId;
import static kz.newt.eppclient.command.EppValidation.optional;

import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** RFC 5733 {@code contact:info}; authInfo remains optional. */
public final class ContactInfo implements EppCommand<EppResponses.ContactInfo> {
    private final EppSpecification specification;
    private final String id;
    private final ContactAuthInfo authInfo;

    private ContactInfo(Builder builder) {
        specification = builder.specification();
        id = contactId(builder.id);
        authInfo = builder.authInfo;
    }

    @Override
    public String operation() {
        return "contact:info";
    }

    public String id() {
        return id;
    }

    public String authInfo() {
        return authInfo == null ? null : authInfo.password();
    }

    public ContactAuthInfo authInfoData() {
        return authInfo;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String id;
        private ContactAuthInfo authInfo;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = optional(value) == null ? null : new ContactAuthInfo(value);
            return this;
        }

        public Builder authInfo(String password, String roid) {
            authInfo = new ContactAuthInfo(password, roid);
            return this;
        }

        public Builder authInfo(ContactAuthInfo value) {
            authInfo = value;
            return this;
        }

        public ContactInfo build() {
            return new ContactInfo(this);
        }
    }
}
