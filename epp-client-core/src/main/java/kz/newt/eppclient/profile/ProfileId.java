package kz.newt.eppclient.profile;

import java.util.Objects;

/**
 * Stable identifier of one exact registry profile.
 *
 * @param family Identifier for the EPP server or profile family.
 * @param version Version of the profile within that family.
 */
public record ProfileId(String family, String version) {
    /**
     * Trims both parts.
     *
     * @throws NullPointerException if a part is null
     * @throws IllegalArgumentException if a part is blank
     */
    public ProfileId {
        family = requirePart(family, "family");
        version = requirePart(version, "version");
    }

    /**
     * Parses the family:version form used in configuration, such as kaznic:2026.
     *
     * @param value identifier text with exactly one colon
     * @return parsed identifier
     * @throws NullPointerException if value is null
     * @throws IllegalArgumentException if value does not have the family:version form
     */
    public static ProfileId parse(String value) {
        Objects.requireNonNull(value, "value");
        int separator = value.indexOf(':');
        if (separator < 1
                || separator == value.length() - 1
                || value.indexOf(':', separator + 1) >= 0) {
            throw new IllegalArgumentException("Profile must have form family:version: " + value);
        }
        return new ProfileId(value.substring(0, separator), value.substring(separator + 1));
    }

    private static String requirePart(String value, String name) {
        Objects.requireNonNull(value, name);
        String normalized = value.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException(name + " must not be blank");
        return normalized;
    }

    @Override
    public String toString() {
        return family + ':' + version;
    }
}
