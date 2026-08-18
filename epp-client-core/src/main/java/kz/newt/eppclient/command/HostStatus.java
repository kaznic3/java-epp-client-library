package kz.newt.eppclient.command;

/** Клиентские статусы хоста, которыми может управлять регистратор. */
public enum HostStatus {
    CLIENT_DELETE_PROHIBITED("clientDeleteProhibited"),
    CLIENT_UPDATE_PROHIBITED("clientUpdateProhibited");

    private final String value;

    HostStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
