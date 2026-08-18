package kz.newt.eppclient;

/** спецификации */
public enum EppSpecification {
    KAZNIC_2025_01_01("2025-01-01"),
    KAZNIC_2026_06_01("2026-06-01");

    private final String id;

    EppSpecification(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    /** Самая поздняя поддерживаемая спецификация; используется сессией по умолчанию. */
    public static EppSpecification latest() {
        EppSpecification[] values = values();
        return values[values.length - 1];
    }
}
