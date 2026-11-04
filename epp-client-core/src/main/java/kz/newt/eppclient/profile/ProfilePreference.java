package kz.newt.eppclient.profile;

/**
 * Explicit profile selection. The legacy auto value is rejected before opening a socket.
 *
 * @param pinned Profile explicitly selected by the application, or empty for automatic selection.
 */
public record ProfilePreference(ProfileId pinned) {
    public static ProfilePreference auto() {
        return new ProfilePreference(null);
    }

    public static ProfilePreference pinned(ProfileId profileId) {
        if (profileId == null) throw new IllegalArgumentException("Pinned profile is required");
        return new ProfilePreference(profileId);
    }

    public static ProfilePreference parse(String value) {
        if (value == null || value.isBlank() || "auto".equalsIgnoreCase(value.trim())) {
            throw new IllegalArgumentException(
                    "server.profile is required: use v1 or an exact ID such as kaznic:2026");
        }
        String requested = value.trim();
        if (requested.matches("(?i)v[1-9][0-9]*")) {
            return pinned(new ProfileId("kaznic", requested.toLowerCase(java.util.Locale.ROOT)));
        }
        return pinned(ProfileId.parse(requested));
    }

    public boolean automatic() {
        return pinned == null;
    }

    @Override
    public String toString() {
        return automatic() ? "auto" : pinned.toString();
    }
}
