package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.response.EppResponses;

/** Проверка доступности одного или нескольких хост-объектов. */
public abstract non-sealed class HostCheck implements EppCommand<EppResponses.HostCheck> {
    private final List<String> names;

    protected HostCheck(Builder<?> builder) {
        if (builder.names.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one host name");
        }
        names = List.copyOf(builder.names);
    }

    @Override
    public final String operation() {
        return "host:check";
    }

    public final List<String> names() {
        return names;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private final List<String> names = new ArrayList<>();

        protected Builder() {}

        public final B addName(String value) {
            names.add(required(value, "host name"));
            return self();
        }

        protected abstract B self();

        public abstract HostCheck build();
    }
}
