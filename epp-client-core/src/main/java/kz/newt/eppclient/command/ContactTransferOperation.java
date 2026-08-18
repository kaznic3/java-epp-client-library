package kz.newt.eppclient.command;

public enum ContactTransferOperation {
    QUERY("query"),
    REQUEST("request"),
    APPROVE("approve"),
    REJECT("reject"),
    CANCEL("cancel");
    private final String value;

    ContactTransferOperation(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
