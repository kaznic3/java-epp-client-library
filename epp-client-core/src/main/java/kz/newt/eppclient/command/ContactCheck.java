package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.contactId;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Checks whether one or more contact identifiers are available. */
public final class ContactCheck implements EppCommand<EppResponses.ContactCheck> {
    private final EppSpecification specification;
    private final List<String> ids;

    private ContactCheck(Builder builder) {
        specification = Objects.requireNonNull(builder.specification, "specification");
        if (builder.ids.isEmpty())
            throw new IllegalArgumentException("Enter at least one contact ID");
        ids = List.copyOf(builder.ids);
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    @Override
    public String operation() {
        return "contact:check";
    }

    public List<String> ids() {
        return ids;
    }

    public static final class Builder {
        private final EppSpecification specification;
        private final List<String> ids = new ArrayList<>();

        public Builder(EppSpecification specification) {
            this.specification = specification;
        }

        public Builder addId(String value) {
            ids.add(contactId(value));
            return this;
        }

        public ContactCheck build() {
            return new ContactCheck(this);
        }
    }
}
