package kz.newt.eppclient.spec.v20260601;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.command.DomainDigitalSignature;
import kz.newt.eppclient.command.DomainSignerRole;

/** domain:update с CMS-подписями KZ Law Extension 2.0. */
public final class DomainUpdate extends kz.newt.eppclient.command.DomainUpdate {
    private final List<DomainDigitalSignature> digitalSignatures;

    private DomainUpdate(Builder b) {
        super(b, !b.digitalSignatures.isEmpty());
        digitalSignatures = List.copyOf(b.digitalSignatures);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public List<DomainDigitalSignature> digitalSignatures() {
        return digitalSignatures;
    }

    public boolean hasKzLawChanges() {
        return registrationPurpose() != null || !digitalSignatures.isEmpty();
    }

    public static final class Builder
            extends kz.newt.eppclient.command.DomainUpdate.Builder<Builder> {
        private final List<DomainDigitalSignature> digitalSignatures = new ArrayList<>();

        Builder() {}

        public Builder addDigitalSignature(DomainSignerRole signerRole, String base64Cms) {
            digitalSignatures.add(new DomainDigitalSignature(signerRole, base64Cms));
            return this;
        }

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
