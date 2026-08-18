package kz.newt.eppclient.spec.v20260601;

import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.command.ContactResidenceDetails;

/**
 * Команда contact:create для версии KAZNIC_2026_06_01. Серверный профиль требует имя, организацию,
 * полный адрес, voice, fax, e-mail, authInfo и полный блок residenceDetails из Contact Extension
 * 1.0.
 */
public final class ContactCreate extends kz.newt.eppclient.command.ContactCreate {
    private final ContactResidenceDetails residenceDetails;

    private ContactCreate(Builder builder) {
        super(builder);
        if (postalInfos().stream().anyMatch(postal -> postal.name() == null)) {
            throw new IllegalArgumentException(
                    "Each contact postal block requires a name for specification 2026-06-01");
        }
        if (postalInfos().stream().anyMatch(postal -> postal.organization() == null)) {
            throw new IllegalArgumentException(
                    "Each contact postal block requires an organization for specification 2026-06-01");
        }
        if (voice() == null)
            throw new IllegalArgumentException("Enter phone for specification 2026-06-01");
        if (fax() == null)
            throw new IllegalArgumentException("Enter fax for specification 2026-06-01");
        residenceDetails =
                builder.residenceDetails != null
                        ? builder.residenceDetails
                        : new ContactResidenceDetails(
                                builder.residenceCountry,
                                builder.residenceIdType,
                                builder.residenceIdValue);
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public ContactResidenceDetails residenceDetails() {
        return residenceDetails;
    }

    public String residenceCountry() {
        return residenceDetails.country();
    }

    public String residenceIdType() {
        return residenceDetails.externalIdType();
    }

    public String residenceIdValue() {
        return residenceDetails.externalIdValue();
    }

    public boolean hasResidenceDetails() {
        return residenceDetails != null;
    }

    @Override
    public Set<String> requiredExtensionUris() {
        return Set.of(EppXml.CONTACT_EXTENSION_URI);
    }

    /** Created by {@link KazNicCommandFactory}. */
    public static final class Builder
            extends kz.newt.eppclient.command.ContactCreate.Builder<Builder> {
        private ContactResidenceDetails residenceDetails;
        private String residenceCountry;
        private String residenceIdType;
        private String residenceIdValue;

        Builder() {}

        /** Required contact-ext 1.0 residence details for the KazNIC 2026 server profile. */
        public Builder residenceDetails(ContactResidenceDetails value) {
            residenceDetails = value;
            residenceCountry = null;
            residenceIdType = null;
            residenceIdValue = null;
            return this;
        }

        /** String form kept for source compatibility; validation happens in build(). */
        public Builder residenceDetails(String country, String idType, String idValue) {
            residenceDetails = null;
            residenceCountry = country;
            residenceIdType = idType;
            residenceIdValue = idValue;
            return this;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ContactCreate build() {
            return new ContactCreate(this);
        }
    }
}
