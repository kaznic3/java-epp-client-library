package kz.kaznic.eppclient.command;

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
    /** Contact fields addressable by the RFC 5733 disclosure element. */
    public enum Field {
        /** International contact name. */
        NAME_INT("name", "int"),
        /** Localized contact name. */
        NAME_LOC("name", "loc"),
        /** International organization name. */
        ORG_INT("org", "int"),
        /** Localized organization name. */
        ORG_LOC("org", "loc"),
        /** International postal address. */
        ADDR_INT("addr", "int"),
        /** Localized postal address. */
        ADDR_LOC("addr", "loc"),
        /** Voice telephone number. */
        VOICE("voice", null),
        /** Fax telephone number. */
        FAX("fax", null),
        /** Email address. */
        EMAIL("email", null);

        private final String element;
        private final String type;

        Field(String element, String type) {
            this.element = element;
            this.type = type;
        }

        /**
         * Returns the contact namespace element selected by this field.
         *
         * @return local XML element name
         */
        public String element() {
            return element;
        }

        /**
         * Returns the postal representation qualifier.
         *
         * @return int, loc, or null for fields without a type attribute
         */
        public String type() {
            return type;
        }

        /**
         * Parses a field name case-insensitively, accepting colon or underscore qualifiers.
         * Unqualified name, org and addr select their international variants.
         *
         * @param value field name such as voice, email, name:int or addr:loc
         * @return selected disclosure field
         * @throws IllegalArgumentException if the field is unknown
         * @throws NullPointerException if value is null
         */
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

    /**
     * Copies the selected fields into an immutable set.
     *
     * @throws IllegalArgumentException if fields is null or empty
     * @throws NullPointerException if fields contains null
     */
    public Disclose {
        if (fields == null || fields.isEmpty())
            throw new IllegalArgumentException("disclose requires at least one field");
        fields = Set.copyOf(EnumSet.copyOf(fields));
    }
}
