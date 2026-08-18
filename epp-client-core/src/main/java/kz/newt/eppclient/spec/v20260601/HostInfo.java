package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppSpecification;

public final class HostInfo extends kz.newt.eppclient.command.HostInfo {
    private HostInfo(Builder b) {
        super(b);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public static final class Builder extends kz.newt.eppclient.command.HostInfo.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public HostInfo build() {
            return new HostInfo(this);
        }
    }
}
