package kz.newt.eppclient.spec.v20250101;

import kz.newt.eppclient.EppSpecification;

public final class DomainInfo extends kz.newt.eppclient.command.DomainInfo {
    private DomainInfo(Builder b) {
        super(b);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2025_01_01;
    }

    public static final class Builder
            extends kz.newt.eppclient.command.DomainInfo.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public DomainInfo build() {
            return new DomainInfo(this);
        }
    }
}
