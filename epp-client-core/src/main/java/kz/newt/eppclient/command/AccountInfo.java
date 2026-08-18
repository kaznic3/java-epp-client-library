package kz.newt.eppclient.command;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.response.EppResponses;

/** Requests registrar balance and optionally locked-domain details. */
public final class AccountInfo implements EppCommand<EppResponses.AccountInfo> {
    private final EppSpecification specification;
    private final Set<AccountField> fields;

    private AccountInfo(Builder builder) {
        specification = Objects.requireNonNull(builder.specification, "specification");
        fields = Set.copyOf(builder.fields);
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    @Override
    public String operation() {
        return "account:info";
    }

    @Override
    public Set<String> requiredExtensionUris() {
        return Set.of(EppXml.ACCOUNT_EXTENSION_URI);
    }

    public Set<AccountField> fields() {
        return fields;
    }

    public static final class Builder {
        private final EppSpecification specification;
        private final EnumSet<AccountField> fields =
                EnumSet.of(
                        AccountField.BALANCE,
                        AccountField.CREDIT_LIMIT,
                        AccountField.LOCKED_AMOUNT);

        public Builder(EppSpecification specification) {
            this.specification = specification;
        }

        public Builder addField(AccountField value) {
            fields.add(Objects.requireNonNull(value, "account field"));
            return this;
        }

        public Builder includeLockedDomains() {
            return addField(AccountField.LOCKED_DOMAINS);
        }

        public AccountInfo build() {
            return new AccountInfo(this);
        }
    }
}
