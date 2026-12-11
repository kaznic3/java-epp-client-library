package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.required;

import java.util.Locale;
import java.util.Set;

/**
 * RFC 5731 domain:contact association. The role is one of {@code admin}, {@code billing}, or {@code
 * tech}.
 *
 * @param type role assigned to the contact within the domain
 * @param id client identifier of the referenced contact object
 */
public record ContactReference(String type, String id) {
    /** Contact roles allowed in a domain: admin, billing and tech. */
    public static final Set<String> TYPES = Set.of("admin", "billing", "tech");

    /** Validates the contact role and client identifier. */
    public ContactReference {
        type = required(type, "contact type").toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type))
            throw new IllegalArgumentException("Contact type must be admin, billing or tech");
        id = CommandValidation.clientIdentifier(id, "contact id");
    }
}
