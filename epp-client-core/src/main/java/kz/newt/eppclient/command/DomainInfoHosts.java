package kz.newt.eppclient.command;

/** Объём сведений о связанных хостах в domain:info. */
public enum DomainInfoHosts {
    ALL("all"),
    DELEGATED("del"),
    SUBORDINATE("sub"),
    NONE("none");

    private final String value;

    DomainInfoHosts(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
