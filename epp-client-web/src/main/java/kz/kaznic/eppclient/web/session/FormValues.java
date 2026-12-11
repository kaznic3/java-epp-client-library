package kz.kaznic.eppclient.web.session;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Parsing shared by the object forms; secret fields are read explicitly by each command. */
final class FormValues {
    private FormValues() {}

    static String value(Map<String, String> values, String key) {
        return values.getOrDefault(key, "").trim();
    }

    static String required(Map<String, String> values, String key, String message) {
        String result = value(values, key);
        if (result.isBlank()) throw new IllegalArgumentException(message);
        return result;
    }

    static int number(Map<String, String> values, String key, String message) {
        try {
            return Integer.parseInt(required(values, key, message));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(message, exception);
        }
    }

    static List<String> list(Map<String, String> values, String key) {
        return commaSeparated(values.getOrDefault(key, ""));
    }

    static List<String> commaSeparated(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    static void optional(String value, Consumer<String> receiver) {
        if (!value.isBlank()) receiver.accept(value);
    }
}
