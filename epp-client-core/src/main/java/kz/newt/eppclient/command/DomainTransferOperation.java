package kz.newt.eppclient.command;

/** Операция над заявкой на трансфер домена. */
public enum DomainTransferOperation {
    QUERY("query"),
    REQUEST("request"),
    APPROVE("approve"),
    REJECT("reject"),
    CANCEL("cancel");

    private final String value;

    DomainTransferOperation(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
