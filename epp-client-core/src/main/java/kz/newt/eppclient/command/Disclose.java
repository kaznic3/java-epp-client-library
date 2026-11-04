package kz.newt.eppclient.command;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * RFC 5733 2.9 contact:disclose. {@code flag=false} asks the server not to publish the listed
 * fields (for example in Whois/RDAP); {@code flag=true} asks it to publish them.
 *
 * @param flag Whether the selected contact fields are disclosed.
 * @param fields Contact fields governed by the disclosure setting.
 */
public record Disclose(boolean flag, Set<Field> fields) {
    public enum Field {
        NAME_INT("name", "int"),
        NAME_LOC("name", "loc"),
        ORG_INT("org", "int"),
        ORG_LOC("org", "loc"),
        ADDR_INT("addr", "int"),
        ADDR_LOC("addr", "loc"),
        VOICE("voice", null),
        FAX("fax", null),
        EMAIL("email", null);

        private final String element;
        private final String type;

        Field(String element, String type) {
            this.element = element;
            this.type = type;
        }

        public String element() {
            return element;
        }

        /** {@code int}, {@code loc} or null for elements without a type attribute. */
        public String type() {
            return type;
        }

        /** Parses {@code voice}, {@code email}, {@code name:int}, {@code addr:loc} and so on. */
        public static Field parse(String value) {
            String normalized = value.trim().toUpperCase(Locale.ROOT).replace(':', '_');
            if (normalized.equals("NAME") || normalized.equals("ORG") || normalized.equals("ADDR"))
                normalized += "_INT";
            try {
                return Field.valueOf(normalized);
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Unknown disclose field: " + value, exception);
            }
        }
    }

    public Disclose {
        if (fields == null || fields.isEmpty())
            throw new IllegalArgumentException("disclose requires at least one field");
        fields = Set.copyOf(EnumSet.copyOf(fields));
    }
}
