package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.Locale;
import java.util.Set;

/** RFC 5731 domain:contact; the type is one of admin, billing or tech. */
public record ContactReference(String type, String id) {
    public static final Set<String> TYPES = Set.of("admin", "billing", "tech");

    public ContactReference {
        type = required(type, "contact type").toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type))
            throw new IllegalArgumentException("Contact type must be admin, billing or tech");
        id = CommandValidation.clientIdentifier(id, "contact id");
    }
}
