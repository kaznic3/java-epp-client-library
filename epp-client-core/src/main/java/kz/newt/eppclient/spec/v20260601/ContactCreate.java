package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;

import java.util.Set;

import static kz.newt.eppclient.command.EppValidation.countryCode;
import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.externalIdType;
import static kz.newt.eppclient.command.EppValidation.externalIdValue;
import static kz.newt.eppclient.command.EppValidation.validateKazakhstanExternalId;

/**
 * Команда contact:create для версии KAZNIC_2026_06_01. Серверный профиль
 * требует имя, организацию, полный адрес, voice, fax, e-mail, authInfo и
 * полный блок residenceDetails из Contact Extension 1.0.
 */
public final class ContactCreate extends kz.newt.eppclient.command.ContactCreate {
    private final String residenceCountry;
    private final String residenceIdType;
    private final String residenceIdValue;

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
        if (voice() == null) throw new IllegalArgumentException("Enter phone for specification 2026-06-01");
        if (fax() == null) throw new IllegalArgumentException("Enter fax for specification 2026-06-01");
        String country = countryCode(builder.residenceCountry, "residence country");
        String idType = externalIdType(builder.residenceIdType);
        String idValue = externalIdValue(builder.residenceIdValue);
        if ("KZ".equals(country)) validateKazakhstanExternalId(idType, idValue);
        residenceCountry = country;
        residenceIdType = idType;
        residenceIdValue = idValue;
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public String residenceCountry() {
        return residenceCountry;
    }

    public String residenceIdType() {
        return residenceIdType;
    }

    public String residenceIdValue() {
        return residenceIdValue;
    }

    public boolean hasResidenceDetails() {
        return residenceCountry != null;
    }

    @Override
    public Set<String> requiredExtensionUris() {
        return Set.of(EppXml.CONTACT_EXTENSION_URI);
    }

    /** Created by {@link KazNicCommandFactory}. */
    public static final class Builder extends kz.newt.eppclient.command.ContactCreate.Builder<Builder> {
        private String residenceCountry;
        private String residenceIdType;
        private String residenceIdValue;

        Builder() {
        }

        /** Required contact-ext 1.0 residence details for the KazNIC 2026 server profile. */
        public Builder residenceDetails(String country, String idType, String idValue) {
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
