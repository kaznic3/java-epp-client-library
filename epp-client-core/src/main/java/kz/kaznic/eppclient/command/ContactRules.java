package kz.kaznic.eppclient.command;

/**
 * Profile-specific validation applied before a command can reach the network.
 *
 * @param residenceAllowed Whether this profile permits residence details for a contact.
 * @param residenceRequired Whether this profile requires residence details for a contact.
 */
public record ContactRules(boolean residenceAllowed, boolean residenceRequired) {
    /** Validates the consistency of profile residence-detail rules. */
    public ContactRules {
        if (residenceRequired && !residenceAllowed) {
            throw new IllegalArgumentException("Required residence details must be allowed");
        }
    }

    /**
     * Creates the standard rules that do not accept residence details.
     *
     * @return rules with residence details disabled
     */
    public static ContactRules standard() {
        return new ContactRules(false, false);
    }

    /**
     * Checks whether supplied residence details satisfy this profile's policy.
     *
     * @param residence residence details supplied with the contact command
     * @throws IllegalArgumentException if details are disallowed or required details are absent
     */
    public void validate(ResidenceDetails residence) {
        if (!residenceAllowed && residence != null) {
            throw new IllegalArgumentException(
                    "Selected profile does not support residenceDetails");
        }
        if (residenceRequired && residence == null) {
            throw new IllegalArgumentException("Selected profile requires residenceDetails");
        }
    }
}
