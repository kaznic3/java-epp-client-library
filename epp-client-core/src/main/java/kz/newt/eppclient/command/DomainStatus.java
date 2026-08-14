package kz.newt.eppclient.command;

/** Клиентские статусы домена, которыми может управлять регистратор. */
public enum DomainStatus {
    CLIENT_DELETE_PROHIBITED("clientDeleteProhibited"),
    CLIENT_HOLD("clientHold"),
    CLIENT_RENEW_PROHIBITED("clientRenewProhibited"),
    CLIENT_TRANSFER_PROHIBITED("clientTransferProhibited"),
    CLIENT_UPDATE_PROHIBITED("clientUpdateProhibited");

    private final String value;

    DomainStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
