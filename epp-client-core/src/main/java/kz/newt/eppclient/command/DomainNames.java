package kz.newt.eppclient.command;

import java.net.IDN;
import java.util.Locale;

/**
 * Host and domain name syntax shared by every command.
 *
 * <ul>
 *   <li>RFC 1034 3.5, RFC 1035 2.3.4, RFC 1123 2.1, RFC 2181 11: LDH labels of 1..63 octets, the
 *       whole name at most 253 characters in text form, no empty labels, no trailing root dot.
 *   <li>RFC 3490 (IDNA), RFC 3491 (Nameprep), RFC 3492 (Punycode), RFC 3454 (stringprep): a Unicode
 *       name such as {@code пример.қаз} is converted to its A-label form, {@code
 *       xn--e1afmkfd.xn--80ao21a}. {@link IDN} implements exactly this IDNA2003 profile.
 *   <li>The top-level label cannot be all-numeric (RFC 1123 2.1), so a name is never confused with
 *       an IPv4 literal.
 * </ul>
 *
 * EPP always carries the lower-case A-label; {@link #toUnicode(String)} is for display only.
 */
public final class DomainNames {
    public static final int MAX_NAME_LENGTH = 253;
    public static final int MAX_LABEL_LENGTH = 63;

    private DomainNames() {}

    /** Normalized A-label form of a domain or host name; rejects invalid syntax. */
    public static String normalize(String value, String field) {
        String trimmed = CommandValidation.required(value, field);
        String ascii;
        try {
            ascii = IDN.toASCII(trimmed, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " " + trimmed + ": " + exception.getMessage(), exception);
        }
        if (ascii.endsWith(".")) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " " + trimmed + ": trailing dot is not allowed in EPP");
        }
        if (ascii.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " " + trimmed + ": longer than 253 characters");
        }
        String[] labels = ascii.split("\\.", -1);
        if (labels.length < 2) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " " + trimmed + ": at least two labels are required");
        }
        for (String label : labels) checkLabel(label, field, trimmed);
        if (labels[labels.length - 1].chars().allMatch(Character::isDigit)) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " " + trimmed + ": top-level label cannot be numeric");
        }
        return ascii;
    }

    /** Unicode presentation of an A-label name; returns the input when it is not decodable. */
    public static String toUnicode(String ascii) {
        if (ascii == null || ascii.isBlank()) return ascii == null ? "" : ascii;
        try {
            return IDN.toUnicode(ascii, IDN.USE_STD3_ASCII_RULES);
        } catch (IllegalArgumentException exception) {
            return ascii;
        }
    }

    /** True when {@code name} equals {@code zone} or lies below it; both in normalized form. */
    public static boolean isWithin(String name, String zone) {
        return name.equals(zone) || name.endsWith("." + zone);
    }

    private static void checkLabel(String label, String field, String original) {
        if (label.isEmpty() || label.length() > MAX_LABEL_LENGTH) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " " + original + ": label length must be 1..63");
        }
        if (!label.matches("[a-z0-9-]+") || label.startsWith("-") || label.endsWith("-")) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " " + original + ": label " + label + " is not LDH");
        }
        if (label.startsWith("xn--")) {
            String unicode;
            try {
                unicode = IDN.toUnicode(label, IDN.USE_STD3_ASCII_RULES);
            } catch (IllegalArgumentException exception) {
                unicode = label;
            }
            if (unicode.equals(label)) {
                throw new IllegalArgumentException(
                        "Invalid " + field + " " + original + ": malformed A-label " + label);
            }
        }
    }
}
