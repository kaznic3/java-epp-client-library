package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Удаление домена. */
public final class DomainDelete implements EppCommand<EppResponses.DomainDelete> {
    private final EppSpecification specification;
    private final String name;

    private DomainDelete(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "domain name");
    }

    @Override
    public String operation() {
        return "domain:delete";
    }

    public String name() {
        return name;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String name;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public DomainDelete build() {
            return new DomainDelete(this);
        }
    }
}
