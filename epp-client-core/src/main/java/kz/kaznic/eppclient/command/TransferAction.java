package kz.kaznic.eppclient.command;

/** RFC 5730 transfer operation carried by the op attribute of a transfer command. */
public enum TransferAction {
    /** Reads the state of a pending or completed transfer. */
    QUERY("query"),
    /** Asks to move the object to the requesting registrar; requires authorization data. */
    REQUEST("request"),
    /** Withdraws a transfer requested by this registrar. */
    CANCEL("cancel"),
    /** Approves a transfer away from this registrar. */
    APPROVE("approve"),
    /** Rejects a transfer away from this registrar. */
    REJECT("reject");
    private final String wire;

    TransferAction(String wire) {
        this.wire = wire;
    }

    /**
     * Returns the XML value of the op attribute.
     *
     * @return lower-case operation name
     */
    public String wire() {
        return wire;
    }
}
