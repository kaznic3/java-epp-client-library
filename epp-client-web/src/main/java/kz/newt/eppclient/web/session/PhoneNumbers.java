package kz.newt.eppclient.web.session;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Phone numbers as people write them, turned into the EPP form {@code +CC.NUMBER} (RFC 5733
 * e164StringType). A Kazakhstan number needs no special care: 8 701 123 45 67, +7 701 123 45 67, 7
 * 701 123 45 67 and 701 123 45 67 all become +7.7011234567. Another country keeps its code apart,
 * e.g. +996 555 123456, because country codes differ in length.
 */
public final class PhoneNumbers {
    /** A number in the way the form suggests to type it. */
    public static final String EXAMPLE = "8 701 123 45 67";

    private static final Pattern EPP = Pattern.compile("\\+(\\d{1,3})\\.(\\d{1,14})");
    private static final Pattern SEPARATED =
            Pattern.compile("\\+(\\d{1,3})[\\s().-]+([\\d\\s().-]+)");

    private PhoneNumbers() {}

    /** As {@link #toEpp(String)}; the message of an unreadable number starts with {@code field}. */
    public static String toEpp(String input, String field) {
        try {
            return toEpp(input);
        } catch (IllegalArgumentException unreadable) {
            throw new IllegalArgumentException(field + ": " + unreadable.getMessage(), unreadable);
        }
    }

    /**
     * The EPP value of what was typed, or an empty string for a blank field.
     *
     * @throws IllegalArgumentException with a lower-case Russian explanation of what to fix
     */
    public static String toEpp(String input) {
        String text = input == null ? "" : input.strip();
        if (text.isEmpty()) return "";
        if (!text.matches("[\\d+().\\s-]+"))
            throw new IllegalArgumentException("допустимы цифры, +, пробелы, скобки и дефисы");
        // 00 is the international prefix dialled instead of +.
        if (text.startsWith("00")) text = "+" + text.substring(2);
        String compact = text.replaceAll("[\\s()-]", "");
        Matcher epp = EPP.matcher(compact);
        if (epp.matches()) return checked(epp.group(1), epp.group(2));
        boolean plus = compact.startsWith("+");
        String digits = compact.replaceAll("\\D", "");
        char first = digits.isEmpty() ? ' ' : digits.charAt(0);
        // Kazakhstan and Russia share +7: 8 or 7 before the ten digits. Bare ten digits are read
        // as a Kazakhstan number only when they start with 7, as all of them do; a ten-digit
        // 8 701… is a mistyped number rather than +7 870….
        if (digits.length() == 11 && (first == '7' || !plus && first == '8'))
            return checked("7", digits.substring(1));
        if (!plus && digits.length() == 10 && first == '7') return checked("7", digits);
        Matcher separated = SEPARATED.matcher(text);
        if (plus && separated.matches())
            return checked(separated.group(1), separated.group(2).replaceAll("\\D", ""));
        if (plus && first != '7' && first != ' ')
            throw new IllegalArgumentException(
                    "отделите код страны пробелом, например +996 555 123456");
        throw new IllegalArgumentException("нужно 10 цифр после 8 или +7, например " + EXAMPLE);
    }

    /**
     * The number in the form people read: +7 701 123 45 67 or +996 555123456. Text that is not a
     * readable number comes back unchanged, so a typing mistake stays visible.
     */
    public static String display(String input) {
        String epp;
        try {
            epp = toEpp(input);
        } catch (IllegalArgumentException unreadable) {
            return input == null ? "" : input;
        }
        if (epp.isEmpty()) return "";
        int dot = epp.indexOf('.');
        String country = epp.substring(1, dot);
        String number = epp.substring(dot + 1);
        if (!"7".equals(country)) return "+" + country + " " + number;
        return "+7 "
                + number.substring(0, 3)
                + " "
                + number.substring(3, 6)
                + " "
                + number.substring(6, 8)
                + " "
                + number.substring(8);
    }

    /** +7 numbers have exactly ten digits; E.164 allows 15 digits with the country code. */
    private static String checked(String country, String number) {
        if ("7".equals(country) && number.length() != 10)
            throw new IllegalArgumentException("после +7 нужно 10 цифр, например " + EXAMPLE);
        if (country.charAt(0) == '0' || number.length() < 4)
            throw new IllegalArgumentException("номер слишком короткий");
        if (country.length() + number.length() > 15)
            throw new IllegalArgumentException("номер длиннее 15 цифр");
        return "+" + country + "." + number;
    }
}
