package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import kz.newt.eppclient.response.EppResponses;

/** Удаление домена. */
public abstract non-sealed class DomainDelete implements EppCommand<EppResponses.DomainDelete> {
    private final String name;

    protected DomainDelete(Builder<?> builder) {
        name = required(builder.name, "domain name");
    }

    @Override
    public final String operation() {
        return "domain:delete";
    }

    public final String name() {
        return name;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private String name;

        protected Builder() {}

        public final B name(String value) {
            name = value;
            return self();
        }

        protected abstract B self();

        public abstract DomainDelete build();
    }
}
