package kz.newt.eppclient.command;

import java.util.Locale;

/** Проверка общих полей, во время выполнения функции build(). */
public final class EppValidation {
    private EppValidation() {}

    /** Возвращает усеченное значение или null, если значение пустое. */
    public static String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Возвращает усеченное непустое значение или сообщает об отсутствующем поле. */
    public static String required(String value, String name) {
        String result = optional(value);
        if (result == null) {
            throw new IllegalArgumentException("Enter " + name);
        }
        return result;
    }

    /** Возвращает двухбуквенный код страны в верхнем регистре, например, KZ. */
    public static String countryCode(String value, String name) {
        String result = required(value, name).toUpperCase(Locale.ROOT);
        if (!result.matches("[A-Z]{2}")) {
            throw new IllegalArgumentException(name + " must contain a two-letter country code");
        }
        return result;
    }

    /** Optional RFC 5730 eppcom:roidType, for example SH8013-REP. */
    public static String roid(String value, String name) {
        String result = optional(value);
        if (result != null && !result.matches("\\w{1,80}-\\w{1,8}")) {
            throw new IllegalArgumentException(
                    name + " must use the eppcom-1.0 roidType form, for example SH8013-REP");
        }
        return result;
    }

    /** RFC 5730 eppcom:clIDType used by RFC 5733 contact identifiers. */
    public static String contactId(String value) {
        String result = required(value, "contact ID");
        if (result.length() < 3 || result.length() > 16) {
            throw new IllegalArgumentException(
                    "Contact ID must contain between 3 and 16 characters");
        }
        return result;
    }

    public static String externalIdType(String value) {
        String result = required(value, "residence ID type").toUpperCase(Locale.ROOT);
        if (!result.matches("[A-Z]{1,20}")) {
            throw new IllegalArgumentException(
                    "Residence ID type must contain 1 to 20 Latin letters");
        }
        return result;
    }

    public static String externalIdValue(String value) {
        String result = required(value, "residence ID value");
        if (result.length() > 50) {
            throw new IllegalArgumentException("Residence ID value must not exceed 50 characters");
        }
        return result;
    }

    /** RFC 5733 E.164 form: +country-code.subscriber-number. */
    public static String e164(String value, String name, boolean mandatory) {
        String result = mandatory ? required(value, name) : optional(value);
        if (result != null
                && (result.length() > 17 || !result.matches("\\+[0-9]{1,3}\\.[0-9]{1,14}"))) {
            throw new IllegalArgumentException(name + " must use E.164 form such as +7.7172000000");
        }
        return result;
    }

    public static String email(String value) {
        return email(value, true);
    }

    public static String email(String value, boolean mandatory) {
        String result = mandatory ? required(value, "e-mail") : optional(value);
        if (result == null) return null;
        if (result.length() > 255 || !result.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new IllegalArgumentException("E-mail has invalid format");
        }
        return result;
    }

    public static String maxLength(String value, String name, int maximum, boolean mandatory) {
        String result = mandatory ? required(value, name) : optional(value);
        if (result != null && result.length() > maximum) {
            throw new IllegalArgumentException(
                    name + " must not exceed " + maximum + " characters");
        }
        return result;
    }

    /** RFC 5733 requires {@code postalInfo type="int"} to contain only US-ASCII. */
    public static void ascii(String value, String name) {
        if (value != null && value.codePoints().anyMatch(codePoint -> codePoint > 0x7f)) {
            throw new IllegalArgumentException(name + " must contain only US-ASCII characters");
        }
    }

    /** Проверяет контрольную цифру казахстанского ИИН или БИН. */
    public static void validateKazakhstanExternalId(String type, String value) {
        if (!"IIN".equals(type) && !"BIN".equals(type)) {
            throw new IllegalArgumentException("KZ residence ID type must be IIN or BIN");
        }
        if (!value.matches("[0-9]{12}")) {
            throw new IllegalArgumentException("KZ BIN/IIN must contain exactly 12 digits");
        }
        int[] first = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
        int[] second = {3, 4, 5, 6, 7, 8, 9, 10, 11, 1, 2};
        int checksum = checksum(value, first);
        if (checksum == 10) checksum = checksum(value, second);
        if (checksum == 10 || checksum != value.charAt(11) - '0') {
            throw new IllegalArgumentException("KZ " + type + " has an invalid checksum");
        }
    }

    private static int checksum(String value, int[] weights) {
        int sum = 0;
        for (int index = 0; index < weights.length; index++) {
            sum += (value.charAt(index) - '0') * weights[index];
        }
        return sum % 11;
    }
}
