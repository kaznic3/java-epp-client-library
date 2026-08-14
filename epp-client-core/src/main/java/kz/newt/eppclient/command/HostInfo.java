package kz.newt.eppclient.command;

import kz.newt.eppclient.response.EppResponses;

import static kz.newt.eppclient.command.EppValidation.required;

/** Запрос информации о хост-объекте. */
public non-sealed abstract class HostInfo implements EppCommand<EppResponses.HostInfo> {
    private final String name;
    protected HostInfo(Builder<?> builder) { name = required(builder.name, "host name"); }
    @Override public final String operation() { return "host:info"; }
    public final String name() { return name; }

    public abstract static class Builder<B extends Builder<B>> {
        private String name;
        protected Builder() { }
        public final B name(String value) { name = value; return self(); }
        protected abstract B self();
        public abstract HostInfo build();
    }
}
