package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppSpecification;

public final class HostDelete extends kz.newt.eppclient.command.HostDelete {
    private HostDelete(Builder b) {
        super(b);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public static final class Builder
            extends kz.newt.eppclient.command.HostDelete.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public HostDelete build() {
            return new HostDelete(this);
        }
    }
}
