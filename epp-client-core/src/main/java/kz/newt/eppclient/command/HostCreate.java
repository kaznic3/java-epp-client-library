package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import kz.newt.eppclient.response.EppResponses;

/** Создание хост-объекта. */
public abstract non-sealed class HostCreate implements EppCommand<EppResponses.HostCreate> {
    private final String name;
    private final Set<HostAddress> addresses;

    protected HostCreate(Builder<?> builder) {
        name = required(builder.name, "host name");
        addresses = Collections.unmodifiableSet(new LinkedHashSet<>(builder.addresses));
    }

    @Override
    public final String operation() {
        return "host:create";
    }

    public final String name() {
        return name;
    }

    public final Set<HostAddress> addresses() {
        return addresses;
    }

    public abstract static class Builder<B extends Builder<B>> {
        private String name;
        private final Set<HostAddress> addresses = new LinkedHashSet<>();

        protected Builder() {}

        public final B name(String value) {
            name = value;
            return self();
        }

        public final B addAddress(IpVersion version, String value) {
            addresses.add(new HostAddress(version, value));
            return self();
        }

        protected abstract B self();

        public abstract HostCreate build();
    }
}
