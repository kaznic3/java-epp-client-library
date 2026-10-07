package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.required;

public record ContactReference(String type, String id) {
    public ContactReference {
        type = required(type, "contact type");
        id = required(id, "contact id");
    }
}
