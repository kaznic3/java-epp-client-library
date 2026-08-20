package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Запрос информации о домене. */
public final class DomainInfo implements EppCommand<EppResponses.DomainInfo> {
    private final EppSpecification specification;
    private final String name;
    private final DomainInfoHosts hosts;
    private final String authInfo;

    private DomainInfo(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "domain name");
        hosts = Objects.requireNonNull(builder.hosts, "domain info hosts mode");
        authInfo = optional(builder.authInfo);
    }

    @Override
    public String operation() {
        return "domain:info";
    }

    public String name() {
        return name;
    }

    public DomainInfoHosts hosts() {
        return hosts;
    }

    public String authInfo() {
        return authInfo;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String name;
        private DomainInfoHosts hosts = DomainInfoHosts.ALL;
        private String authInfo;

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder hosts(DomainInfoHosts value) {
            hosts = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public DomainInfo build() {
            return new DomainInfo(this);
        }
    }
}
