package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Создание хост-объекта. */
public final class HostCreate implements EppCommand<EppResponses.HostCreate> {
    private final EppSpecification specification;
    private final String name;
    private final Set<HostAddress> addresses;

    private HostCreate(Builder builder) {
        specification = builder.specification();
        name = required(builder.name, "host name");
        addresses = Collections.unmodifiableSet(new LinkedHashSet<>(builder.addresses));
    }

    @Override
    public String operation() {
        return "host:create";
    }

    public String name() {
        return name;
    }

    public Set<HostAddress> addresses() {
        return addresses;
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    public static final class Builder extends EppCommandBuilder<Builder> {
        private String name;
        private final Set<HostAddress> addresses = new LinkedHashSet<>();

        public Builder(EppSpecification specification) {
            super(specification);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder addAddress(IpVersion version, String value) {
            addresses.add(new HostAddress(version, value));
            return this;
        }

        public HostCreate build() {
            return new HostCreate(this);
        }
    }
}
