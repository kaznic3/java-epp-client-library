package kz.newt.eppclient.spec.v20250101;

import kz.newt.eppclient.EppSpecification;

public final class DomainUpdate extends kz.newt.eppclient.command.DomainUpdate {
    private DomainUpdate(Builder b) {
        super(b);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2025_01_01;
    }

    public static final class Builder
            extends kz.newt.eppclient.command.DomainUpdate.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public DomainUpdate build() {
            return new DomainUpdate(this);
        }
    }
}
