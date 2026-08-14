package kz.newt.eppclient.command;

/** Единица периода регистрации домена по RFC 5731. */
public enum DomainPeriodUnit {
    YEARS("y"),
    MONTHS("m");

    private final String value;

    DomainPeriodUnit(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
