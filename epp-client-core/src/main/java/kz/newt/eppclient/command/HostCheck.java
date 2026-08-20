package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Проверка доступности одного или нескольких хост-объектов. */
public final class HostCheck implements EppCommand<EppResponses.HostCheck> {
    private final EppSpecification specification;
    private final List<String> names;

    private HostCheck(Builder builder) {
        specification = builder.specification();
        if (builder.names.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one host name");
        }
        names = List.copyOf(builder.names);
    }

    @Override
    public String operation() {
        return "host:check";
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
            names.add(required(value, "host name"));
            return this;
        }

        public HostCheck build() {
            return new HostCheck(this);
        }
    }
}
