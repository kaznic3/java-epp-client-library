package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;

import java.util.Set;

import static kz.newt.eppclient.command.EppValidation.countryCode;
import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.externalIdType;
import static kz.newt.eppclient.command.EppValidation.externalIdValue;
import static kz.newt.eppclient.command.EppValidation.validateKazakhstanExternalId;

/** contact:update для KAZNIC_2026_06_01 с необязательным contact-ext:residenceDetails. */
public final class ContactUpdate extends kz.newt.eppclient.command.ContactUpdate {
    private final String residenceCountry;
    private final String residenceIdType;
    private final String residenceIdValue;

    private ContactUpdate(Builder builder) {
        super(builder, builder.hasResidenceInput());
        if (postalInfos().stream().anyMatch(
                postal -> postal.name() == null || postal.organization() == null)) {
            throw new IllegalArgumentException(
                    "Each contact postal update for specification 2026-06-01 requires both name and organization");
        }
        String country = optional(builder.residenceCountry);
        String idType = optional(builder.residenceIdType);
        String idValue = optional(builder.residenceIdValue);
        if (country != null || idType != null || idValue != null) {
            country = countryCode(builder.residenceCountry, "residence country");
            idType = externalIdType(builder.residenceIdType);
            idValue = externalIdValue(builder.residenceIdValue);
            if ("KZ".equals(country)) validateKazakhstanExternalId(idType, idValue);
        }
        residenceCountry = country;
        residenceIdType = idType;
        residenceIdValue = idValue;
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    public String residenceCountry() { return residenceCountry; }
    public String residenceIdType() { return residenceIdType; }
    public String residenceIdValue() { return residenceIdValue; }
    public boolean hasResidenceDetails() { return residenceCountry != null; }

    @Override
    public Set<String> requiredExtensionUris() {
        return hasResidenceDetails() ? Set.of(EppXml.CONTACT_EXTENSION_URI) : Set.of();
    }

    /** Created by {@link KazNicCommandFactory}. */
    public static final class Builder extends kz.newt.eppclient.command.ContactUpdate.Builder<Builder> {
        private String residenceCountry;
        private String residenceIdType;
        private String residenceIdValue;

        Builder() {
        }

        public Builder residenceDetails(String country, String idType, String idValue) {
            residenceCountry = country;
            residenceIdType = idType;
            residenceIdValue = idValue;
            return this;
        }

        private boolean hasResidenceInput() {
            return optional(residenceCountry) != null || optional(residenceIdType) != null
                    || optional(residenceIdValue) != null;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        public ContactUpdate build() {
            return new ContactUpdate(this);
        }
    }
}
