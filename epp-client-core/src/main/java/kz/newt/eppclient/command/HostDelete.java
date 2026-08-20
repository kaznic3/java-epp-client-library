package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Удаление хост-объекта. */
public final class HostDelete implements EppCommand<EppResponses.HostDelete> {
    private final EppSpecification specification;
    private final String name;

    private HostDelete(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "host name");
    }

    @Override
    public String operation() {
        return "host:delete";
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

        public HostDelete build() {
            return new HostDelete(this);
        }
    }
}
