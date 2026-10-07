package kz.newt.eppclient.command;

public enum TransferAction {
    QUERY("query"),
    REQUEST("request"),
    CANCEL("cancel"),
    APPROVE("approve"),
    REJECT("reject");
    private final String wire;

    TransferAction(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
