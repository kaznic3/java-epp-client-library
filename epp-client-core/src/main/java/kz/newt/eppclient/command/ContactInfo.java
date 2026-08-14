package kz.newt.eppclient.command;

import kz.newt.eppclient.response.EppResponses;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.contactId;

/** RFC 5733 {@code contact:info}; authInfo remains optional. */
public non-sealed abstract class ContactInfo implements EppCommand<EppResponses.ContactInfo> {
    private final String id;
    private final ContactAuthInfo authInfo;

    protected ContactInfo(Builder<?> builder) {
        id = contactId(builder.id);
        authInfo = builder.authInfo;
    }

    @Override
    public final String operation() {
        return "contact:info";
    }

    public final String id() {
        return id;
    }

    public final String authInfo() {
        return authInfo == null ? null : authInfo.password();
    }

    public final ContactAuthInfo authInfoData() {
        return authInfo;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private String id;
        private ContactAuthInfo authInfo;

        protected Builder() {
        }

        public final B id(String value) {
            id = value;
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

        protected abstract B self();

        public abstract ContactInfo build();
    }
}
