package kz.newt.eppclient.spec.v20250101;

import kz.newt.eppclient.EppSpecification;

public final class DomainCreate extends kz.newt.eppclient.command.DomainCreate {
    private DomainCreate(Builder b) {
        super(b);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2025_01_01;
    }

    public static final class Builder
            extends kz.newt.eppclient.command.DomainCreate.Builder<Builder> {
        Builder() {}

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public DomainCreate build() {
            return new DomainCreate(this);
        }
    }
}
