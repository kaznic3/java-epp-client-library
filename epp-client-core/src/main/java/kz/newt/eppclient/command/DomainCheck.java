package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Проверка доступности одного или нескольких доменных имён. */
public final class DomainCheck implements EppCommand<EppResponses.DomainCheck> {
    private final EppSpecification specification;
    private final List<String> names;

    private DomainCheck(Builder builder) {
        specification = builder.specification();
        if (builder.names.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one domain name");
        }
        names = List.copyOf(builder.names);
    }

    @Override
    public String operation() {
        return "domain:check";
    }

    public List<String> names() {
        return names;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private final List<String> names = new ArrayList<>();

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder addName(String value) {
            names.add(required(value, "domain name"));
            return this;
        }

        public DomainCheck build() {
            return new DomainCheck(this);
        }
    }
}
