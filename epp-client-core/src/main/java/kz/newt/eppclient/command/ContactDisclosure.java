package kz.newt.eppclient.command;

import java.util.EnumSet;
import java.util.Set;

/** RFC 5733 disclosure exception: flag plus at least one ordered contact field. */
public record ContactDisclosure(boolean allow, Set<ContactDisclosureField> fields) {
    public ContactDisclosure {
        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException(
                    "Contact disclosure must contain at least one field");
        }
        fields = Set.copyOf(EnumSet.copyOf(fields));
    }

    public static ContactDisclosure allow(Set<ContactDisclosureField> fields) {
        return new ContactDisclosure(true, fields);
    }

    public static ContactDisclosure restrict(Set<ContactDisclosureField> fields) {
        return new ContactDisclosure(false, fields);
    }
}
