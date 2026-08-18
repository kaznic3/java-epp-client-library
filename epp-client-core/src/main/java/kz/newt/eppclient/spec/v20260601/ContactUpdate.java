package kz.newt.eppclient.spec.v20260601;

import static kz.newt.eppclient.command.EppValidation.optional;

import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.command.ContactResidenceDetails;

/**
 * contact:update для KAZNIC_2026_06_01 с необязательным contact-ext:residenceDetails.
 *
 * <p>Расширение описывает только замену полного блока residenceDetails: очистить уже сохранённые
 * residence-данные командой update нельзя.
 */
public final class ContactUpdate extends kz.newt.eppclient.command.ContactUpdate {
    private final ContactResidenceDetails residenceDetails;

    private ContactUpdate(Builder builder) {
        super(builder, builder.hasResidenceInput());
        if (postalInfos().stream()
                .anyMatch(postal -> postal.name() == null || postal.organization() == null)) {
            throw new IllegalArgumentException(
                    "Each contact postal update for specification 2026-06-01 requires both name and organization");
        }
        if (builder.residenceDetails != null) {
            residenceDetails = builder.residenceDetails;
        } else if (builder.hasResidenceInput()) {
            residenceDetails =
                    new ContactResidenceDetails(
                            builder.residenceCountry,
                            builder.residenceIdType,
                            builder.residenceIdValue);
        } else {
            residenceDetails = null;
        }
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    /** Полный новый блок residenceDetails или {@code null}, если замена не запрошена. */
    public ContactResidenceDetails residenceDetails() {
        return residenceDetails;
    }

    public String residenceCountry() {
        return residenceDetails == null ? null : residenceDetails.country();
    }

    public String residenceIdType() {
        return residenceDetails == null ? null : residenceDetails.externalIdType();
    }

    public String residenceIdValue() {
        return residenceDetails == null ? null : residenceDetails.externalIdValue();
    }

    public boolean hasResidenceDetails() {
        return residenceDetails != null;
    }

    @Override
    public Set<String> requiredExtensionUris() {
        return hasResidenceDetails() ? Set.of(EppXml.CONTACT_EXTENSION_URI) : Set.of();
    }

    /** Created by {@link KazNicCommandFactory}. */
    public static final class Builder
            extends kz.newt.eppclient.command.ContactUpdate.Builder<Builder> {
        private ContactResidenceDetails residenceDetails;
        private String residenceCountry;
        private String residenceIdType;
        private String residenceIdValue;

        Builder() {}

        /** Заменяет сохранённый блок residenceDetails целиком; очистка не предусмотрена. */
        public Builder replaceResidenceDetails(ContactResidenceDetails value) {
            residenceDetails = value;
            residenceCountry = null;
            residenceIdType = null;
            residenceIdValue = null;
            return this;
        }

        /** String form kept for source compatibility; same full replacement semantics. */
        public Builder residenceDetails(String country, String idType, String idValue) {
            residenceDetails = null;
            residenceCountry = country;
            residenceIdType = idType;
            residenceIdValue = idValue;
            return this;
        }

        private boolean hasResidenceInput() {
            return residenceDetails != null
                    || optional(residenceCountry) != null
                    || optional(residenceIdType) != null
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
