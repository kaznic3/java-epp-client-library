package kz.newt.eppclient.command;

import kz.newt.eppclient.response.EppResponses;

import java.util.ArrayList;
import java.util.List;

import static kz.newt.eppclient.command.EppValidation.required;

/** Проверка доступности одного или нескольких доменных имён. */
public non-sealed abstract class DomainCheck implements EppCommand<EppResponses.DomainCheck> {
    private final List<String> names;

    protected DomainCheck(Builder<?> builder) {
        if (builder.names.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one domain name");
        }
        names = List.copyOf(builder.names);
    }

    @Override
    public final String operation() {
        return "domain:check";
    }

    public final List<String> names() {
        return names;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private final List<String> names = new ArrayList<>();

        protected Builder() {
        }

        public final B addName(String value) {
            names.add(required(value, "domain name"));
            return self();
        }

        protected abstract B self();

        public abstract DomainCheck build();
    }
}
