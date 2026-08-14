package kz.newt.eppclient.command;

/** RFC 5733 fields that can receive exceptional disclosure handling. */
public enum ContactDisclosureField {
    NAME_INTERNATIONAL("name", "int"),
    NAME_LOCALIZED("name", "loc"),
    ORGANIZATION_INTERNATIONAL("org", "int"),
    ORGANIZATION_LOCALIZED("org", "loc"),
    ADDRESS_INTERNATIONAL("addr", "int"),
    ADDRESS_LOCALIZED("addr", "loc"),
    VOICE("voice", null),
    FAX("fax", null),
    EMAIL("email", null);

    private final String elementName;
    private final String postalType;

    ContactDisclosureField(String elementName, String postalType) {
        this.elementName = elementName;
        this.postalType = postalType;
    }

    public String elementName() {
        return elementName;
    }

    public String postalType() {
        return postalType;
    }
}
