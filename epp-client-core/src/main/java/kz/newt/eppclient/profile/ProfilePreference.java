package kz.newt.eppclient.profile;

/** Automatic selection or an explicit profile pin. */
public record ProfilePreference(ProfileId pinned) {
    public static ProfilePreference auto() {
        return new ProfilePreference(null);
    }

    public static ProfilePreference pinned(ProfileId profileId) {
        if (profileId == null) throw new IllegalArgumentException("Pinned profile is required");
        return new ProfilePreference(profileId);
    }

    public static ProfilePreference parse(String value) {
        if (value == null || value.isBlank() || "auto".equalsIgnoreCase(value.trim()))
            return auto();
        return pinned(ProfileId.parse(value.trim()));
    }

    public boolean automatic() {
        return pinned == null;
    }

    @Override
    public String toString() {
        return automatic() ? "auto" : pinned.toString();
    }
}
