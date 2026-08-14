package kz.newt.eppclient.command;

/** Роль связанного с доменом контакта по RFC 5731. */
public enum DomainContactType {
    ADMIN("admin"),
    BILLING("billing"),
    TECH("tech");

    private final String value;

    DomainContactType(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
