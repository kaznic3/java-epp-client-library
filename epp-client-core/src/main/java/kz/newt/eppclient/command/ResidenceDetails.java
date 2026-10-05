package kz.newt.eppclient.command;

/** Registry identity extension used by the 2026 test profile. */
public record ResidenceDetails(String country, String externalIdType, String externalIdValue) {
    public ResidenceDetails {
        country = required(country, "residence country").toUpperCase(java.util.Locale.ROOT);
        if (country.length() != 2)
            throw new IllegalArgumentException("Residence country must be ISO-2");
        externalIdType = required(externalIdType, "externalIdType");
        externalIdValue = required(externalIdValue, "externalIdValue");
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }
}
