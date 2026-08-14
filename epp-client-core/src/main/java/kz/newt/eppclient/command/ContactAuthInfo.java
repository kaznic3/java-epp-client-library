package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

/** Password authorization data with the optional RFC 5730 repository-object ID attribute. */
public record ContactAuthInfo(String password, String roid) {
    public ContactAuthInfo {
        password = required(password, "contact authInfo");
        roid = optional(roid);
    }

    public ContactAuthInfo(String password) {
        this(password, null);
    }

    @Override
    public String toString() {
        return "ContactAuthInfo[password=***, roid=" + roid + "]";
    }
}
