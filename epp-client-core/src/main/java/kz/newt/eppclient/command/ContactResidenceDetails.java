package kz.newt.eppclient.command;

/**
 * Полный блок {@code contact-ext:residenceDetails} из Contact Extension 1.0.
 *
 * <p>Блок составной и передаётся только целиком: страна, тип и значение идентификатора обязательны.
 * Для {@code KZ} допускаются только типы IIN и BIN со значением из 12 цифр и корректной контрольной
 * суммой. Спецификация не описывает очистку блока — существующие данные можно только заменить.
 */
public record ContactResidenceDetails(
        String country, String externalIdType, String externalIdValue) {
    public ContactResidenceDetails {
        country = EppValidation.countryCode(country, "residence country");
        externalIdType = EppValidation.externalIdType(externalIdType);
        externalIdValue = EppValidation.externalIdValue(externalIdValue);
        if ("KZ".equals(country)) {
            EppValidation.validateKazakhstanExternalId(externalIdType, externalIdValue);
        }
    }

    /** externalIdValue содержит ИИН/БИН и не должен попадать в журналы. */
    @Override
    public String toString() {
        return "ContactResidenceDetails[country="
                + country
                + ", externalIdType="
                + externalIdType
                + ", externalIdValue=***]";
    }
}
