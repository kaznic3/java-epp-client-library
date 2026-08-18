package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.contactId;

import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Creates, queries, approves, rejects, or cancels a contact transfer. */
public final class ContactTransfer implements EppCommand<EppResponses.ContactTransfer> {
    private final EppSpecification specification;
    private final ContactTransferOperation transferOperation;
    private final String id;
    private final ContactAuthInfo authInfo;

    private ContactTransfer(Builder builder) {
        specification = Objects.requireNonNull(builder.specification, "specification");
        transferOperation = Objects.requireNonNull(builder.operation, "contact transfer operation");
        id = contactId(builder.id);
        if (builder.authInfo == null) throw new IllegalArgumentException("Enter contact authInfo");
        authInfo = builder.authInfo;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    @Override
    public String operation() {
        return "contact:transfer:" + transferOperation.value();
    }

    public ContactTransferOperation transferOperation() {
        return transferOperation;
    }

    public String id() {
        return id;
    }

    public String authInfo() {
        return authInfo.password();
    }

    public ContactAuthInfo authInfoData() {
        return authInfo;
    }

    public static final class Builder {
        private final EppSpecification specification;
        private ContactTransferOperation operation;
        private String id;
        private ContactAuthInfo authInfo;

        public Builder(EppSpecification specification) {
            this.specification = specification;
        }

        public Builder operation(ContactTransferOperation value) {
            operation = value;
            return this;
        }

        public Builder id(String value) {
            id = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value == null || value.isBlank() ? null : new ContactAuthInfo(value);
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

        public ContactTransfer build() {
            return new ContactTransfer(this);
        }
    }
}
