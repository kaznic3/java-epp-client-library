package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppSpecification;

public final class HostUpdate extends kz.newt.eppclient.command.HostUpdate {
    private HostUpdate(Builder b) {
        super(b);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public static final class Builder
            extends kz.newt.eppclient.command.HostUpdate.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public HostUpdate build() {
            return new HostUpdate(this);
        }
    }
}
