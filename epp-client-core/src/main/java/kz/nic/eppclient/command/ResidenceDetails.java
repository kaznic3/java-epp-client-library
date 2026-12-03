package kz.nic.eppclient.command;

/**
 * Registry identity details supported according to the selected profile's contact rules. On
 * contact:create it is set with {@link ContactCreate.Builder#residenceDetails}; on contact:update
 * it is attached as a {@link CommandExtension}. Format rules belong to the profile.
 *
 * @param country Country code associated with the residence details.
 * @param externalIdType External identity document type of the .KZ registry.
 * @param externalIdValue External identity document value of the .KZ registry.
 */
public record ResidenceDetails(String country, String externalIdType, String externalIdValue)
        implements CommandExtension {
    /**
     * Trims the values and upper-cases the country and document type.
     *
     * @throws IllegalArgumentException if a value is blank or the country is not two letters
     */
    public ResidenceDetails {
        country = required(country, "residence country").toUpperCase(java.util.Locale.ROOT);
        if (!country.matches("[A-Z]{2}"))
            throw new IllegalArgumentException("Residence country must be ISO-2");
        externalIdType =
                required(externalIdType, "externalIdType").toUpperCase(java.util.Locale.ROOT);
        externalIdValue = required(externalIdValue, "externalIdValue");
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }
}
