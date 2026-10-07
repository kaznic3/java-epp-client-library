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
}
