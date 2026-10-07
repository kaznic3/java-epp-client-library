package kz.newt.eppclient.command;

/** Profile-specific validation applied before a command can reach the network. */
public record ContactRules(boolean residenceAllowed, boolean residenceRequired) {
    public ContactRules {
        if (residenceRequired && !residenceAllowed) {
            throw new IllegalArgumentException("Required residence details must be allowed");
        }
    }

    public static ContactRules standard() {
        return new ContactRules(false, false);
    }

    public static ContactRules withRequiredResidence() {
        return new ContactRules(true, true);
    }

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
