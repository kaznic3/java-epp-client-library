package kz.newt.eppclient.command;

import java.util.List;
import java.util.Objects;
import kz.newt.eppclient.profile.ProfileId;

final class CommandValidation {
    private CommandValidation() {}

    static ProfileId profile(ProfileId value) {
        return Objects.requireNonNull(value, "profileId");
    }

    static String required(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }

    static String optional(String value) {
        return value == null ? "" : value.trim();
    }

    static <T> List<T> nonEmpty(List<T> values, String name) {
        if (values == null || values.isEmpty())
            throw new IllegalArgumentException(name + " is required");
        return List.copyOf(values);
    }

    static List<String> identifiers(List<String> values, String name) {
        return nonEmpty(values, name).stream().map(value -> required(value, name)).toList();
    }

    static <T> List<T> copy(List<T> values) {
        return values == null ? List.of() : List.copyOf(values);
    }

    /** RFC 5730 eppcom:clIDType, used for contact identifiers: a token of 3..16 characters. */
    static String clientIdentifier(String value, String name) {
        String result = required(value, name);
        if (result.length() < 3 || result.length() > 16 || !result.matches("\\S+")) {
            throw new IllegalArgumentException(
                    name + " must be 3..16 characters without spaces (RFC 5730 clIDType)");
        }
        return result;
    }

    /** RFC 5733 contact:postalLineType: 1..255 characters; blank means "not provided". */
    static String postalLine(String value, String name) {
        String result = optional(value);
        if (result.length() > 255)
            throw new IllegalArgumentException(name + " must be at most 255 characters");
        return result;
    }

    /** RFC 5733 contact:pcType: at most 16 characters. */
    static String postalCode(String value) {
        String result = optional(value);
        if (result.length() > 16)
            throw new IllegalArgumentException("postalCode must be at most 16 characters");
        return result;
    }

    /** RFC 5733 contact:e164StringType {@code +CC.NUMBER}, at most 17 characters. */
    static String phone(String value, String name) {
        String result = optional(value);
        if (!result.isEmpty() && !result.matches("\\+[0-9]{1,3}\\.[0-9]{1,14}")) {
            throw new IllegalArgumentException(
                    name + " must have E.164 form +CC.NUMBER, for example +7.7012345678");
        }
        return result;
    }

    /** Basic addr-spec shape; the registry performs the authoritative check. */
    static String email(String value) {
        String result = required(value, "email");
        if (!result.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw new IllegalArgumentException("email has an invalid format: " + result);
        return result;
    }

    static String country(String value, String name) {
        String result = required(value, name).toUpperCase(java.util.Locale.ROOT);
        if (!result.matches("[A-Z]{2}"))
            throw new IllegalArgumentException(name + " must be an ISO 3166 alpha-2 code");
        return result;
    }

    static List<CommandExtension> extensions(List<CommandExtension> values) {
        if (values == null) return List.of();
        for (CommandExtension value : values) Objects.requireNonNull(value, "extension");
        return List.copyOf(values);
    }
}
