package kz.newt.eppclient.command;

public enum AccountField {
    BALANCE("balance"),
    CREDIT_LIMIT("creditLimit"),
    LOCKED_AMOUNT("lockedAmount"),
    LOCKED_DOMAINS("lockedDomains");
    private final String element;

    AccountField(String element) {
        this.element = element;
    }

    public String element() {
        return element;
    }
}
