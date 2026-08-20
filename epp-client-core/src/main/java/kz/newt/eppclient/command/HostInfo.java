package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Запрос информации о хост-объекте. */
public final class HostInfo implements EppCommand<EppResponses.HostInfo> {
    private final EppSpecification specification;
    private final String name;

    private HostInfo(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "host name");
    }

    @Override
    public String operation() {
        return "host:info";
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

        public HostInfo build() {
            return new HostInfo(this);
        }
    }
}
