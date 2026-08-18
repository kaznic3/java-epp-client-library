package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppSpecification;

public final class HostCheck extends kz.newt.eppclient.command.HostCheck {
    private HostCheck(Builder b) {
        super(b);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public static final class Builder extends kz.newt.eppclient.command.HostCheck.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public HostCheck build() {
            return new HostCheck(this);
        }
    }
}
