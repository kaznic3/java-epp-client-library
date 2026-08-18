package kz.newt.eppclient.command;

/** Тип IP-адреса в host mapping. */
public enum IpVersion {
    V4("v4"),
    V6("v6");

    private final String value;

    IpVersion(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
