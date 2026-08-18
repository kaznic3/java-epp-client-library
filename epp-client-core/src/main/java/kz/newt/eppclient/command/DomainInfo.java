package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;
import kz.newt.eppclient.response.EppResponses;

/** Запрос информации о домене. */
public abstract non-sealed class DomainInfo implements EppCommand<EppResponses.DomainInfo> {
    private final String name;
    private final DomainInfoHosts hosts;
    private final String authInfo;

    protected DomainInfo(Builder<?> builder) {
        name = required(builder.name, "domain name");
        hosts = Objects.requireNonNull(builder.hosts, "domain info hosts mode");
        authInfo = optional(builder.authInfo);
    }

    @Override
    public final String operation() {
        return "domain:info";
    }

    public final String name() {
        return name;
    }

    public final DomainInfoHosts hosts() {
        return hosts;
    }

    public final String authInfo() {
        return authInfo;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private String name;
        private DomainInfoHosts hosts = DomainInfoHosts.ALL;
        private String authInfo;

        protected Builder() {}

        public final B name(String value) {
            name = value;
            return self();
        }

        public final B hosts(DomainInfoHosts value) {
            hosts = value;
            return self();
        }

        public final B authInfo(String value) {
            authInfo = value;
            return self();
        }

        protected abstract B self();

        public abstract DomainInfo build();
    }
}
