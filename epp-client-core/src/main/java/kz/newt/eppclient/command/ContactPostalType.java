package kz.newt.eppclient.command;

/** RFC 5733 representation used by {@code contact:postalInfo/@type}. */
public enum ContactPostalType {
    INTERNATIONAL("int"),
    LOCALIZED("loc");

    private final String value;

    ContactPostalType(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static ContactPostalType fromValue(String value) {
        return switch (value) {
            case "int" -> INTERNATIONAL;
            case "loc" -> LOCALIZED;
            default -> throw new IllegalArgumentException("Unknown contact postal type: " + value);
        };
    }
}
