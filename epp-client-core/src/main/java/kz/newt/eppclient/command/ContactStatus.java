package kz.newt.eppclient.command;

/**
 * Статусы контакта, которыми управляет регистратор (клиент) по RFC 5733.
 * Остальные статусы (server*, ok, linked, pending*) выставляет только реестр,
 * поэтому в перечислении их нет.
 */
public enum ContactStatus {
    CLIENT_DELETE_PROHIBITED("clientDeleteProhibited"),
    CLIENT_TRANSFER_PROHIBITED("clientTransferProhibited"),
    CLIENT_UPDATE_PROHIBITED("clientUpdateProhibited");

    private final String value;

    ContactStatus(String value) {
        this.value = value;
    }

    /** Значение атрибута s элемента contact:status. */
    public String value() {
        return value;
    }
}
