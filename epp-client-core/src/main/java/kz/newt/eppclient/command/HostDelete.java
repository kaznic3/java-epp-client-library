package kz.newt.eppclient.command;

import kz.newt.eppclient.response.EppResponses;

import static kz.newt.eppclient.command.EppValidation.required;

/** Удаление хост-объекта. */
public non-sealed abstract class HostDelete implements EppCommand<EppResponses.HostDelete> {
    private final String name;
    protected HostDelete(Builder<?> builder) { name = required(builder.name, "host name"); }
    @Override public final String operation() { return "host:delete"; }
    public final String name() { return name; }

    public abstract static class Builder<B extends Builder<B>> {
        private String name;
        protected Builder() { }
        public final B name(String value) { name = value; return self(); }
        protected abstract B self();
        public abstract HostDelete build();
    }
}
