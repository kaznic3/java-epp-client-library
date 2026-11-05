package kz.newt.rdap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Human-readable outline of an RFC 7483 response: object class, handle, names, status, events,
 * entities with roles and vCard full names, name servers, secure DNS data, notices and errors.
 */
public final class RdapSummary {
    private RdapSummary() {}

    /**
     * Renders the main fields of a parsed RDAP response as indented text lines.
     *
     * @param json value returned by {@link Json#parse(String)}, or null
     * @return lines for display; a placeholder line when the value is not an object
     */
    public static List<String> lines(Object json) {
        Map<String, Object> root = Json.object(json);
        List<String> lines = new ArrayList<>();
        if (root.isEmpty()) {
            lines.add("(no JSON)");
            return lines;
        }
        if (root.containsKey("errorCode")) {
            lines.add(
                    "RDAP error "
                            + Json.string(root.get("errorCode"))
                            + ": "
                            + Json.string(root.get("title")));
            for (Object line : Json.array(root.get("description")))
                lines.add("  " + Json.string(line));
            return lines;
        }
        object(root, "", lines);
        for (String key :
                List.of("domainSearchResults", "nameserverSearchResults", "entitySearchResults")) {
            for (Object item : Json.array(root.get(key))) {
                lines.add("—");
                object(Json.object(item), "  ", lines);
            }
        }
        for (Object notice : Json.array(root.get("notices"))) {
            Map<String, Object> value = Json.object(notice);
            lines.add("notice: " + Json.string(value.get("title")));
        }
        return lines;
    }

    private static void object(Map<String, Object> value, String indent, List<String> lines) {
        add(lines, indent, "class", value.get("objectClassName"));
        add(lines, indent, "handle", value.get("handle"));
        add(lines, indent, "ldhName", value.get("ldhName"));
        add(lines, indent, "unicodeName", value.get("unicodeName"));
        List<Object> status = Json.array(value.get("status"));
        if (!status.isEmpty())
            lines.add(
                    indent
                            + "status: "
                            + String.join(", ", status.stream().map(Json::string).toList()));
        for (Object event : Json.array(value.get("events"))) {
            Map<String, Object> item = Json.object(event);
            lines.add(
                    indent
                            + "event: "
                            + Json.string(item.get("eventAction"))
                            + " "
                            + Json.string(item.get("eventDate")));
        }
        for (Object nameserver : Json.array(value.get("nameservers"))) {
            lines.add(indent + "ns: " + Json.string(Json.object(nameserver).get("ldhName")));
        }
        Map<String, Object> secure = Json.object(value.get("secureDNS"));
        if (!secure.isEmpty()) {
            lines.add(
                    indent
                            + "secureDNS: delegationSigned="
                            + Json.string(secure.get("delegationSigned")));
            for (Object ds : Json.array(secure.get("dsData"))) {
                Map<String, Object> item = Json.object(ds);
                lines.add(
                        indent
                                + "  DS "
                                + Json.string(item.get("keyTag"))
                                + " "
                                + Json.string(item.get("algorithm"))
                                + " "
                                + Json.string(item.get("digestType"))
                                + " "
                                + Json.string(item.get("digest")));
            }
        }
        for (Object entity : Json.array(value.get("entities"))) {
            Map<String, Object> item = Json.object(entity);
            lines.add(
                    indent
                            + "entity "
                            + Json.string(item.get("handle"))
                            + " "
                            + Json.array(item.get("roles")).stream().map(Json::string).toList()
                            + fullName(item));
        }
    }

    /** jCard (RFC 7095) "fn" property of an entity, if present. */
    private static String fullName(Map<String, Object> entity) {
        List<Object> vcard = Json.array(entity.get("vcardArray"));
        if (vcard.size() < 2) return "";
        for (Object property : Json.array(vcard.get(1))) {
            List<Object> parts = Json.array(property);
            if (parts.size() >= 4 && "fn".equals(Json.string(parts.get(0))))
                return " — " + Json.string(parts.get(3));
        }
        return "";
    }

    private static void add(List<String> lines, String indent, String label, Object value) {
        if (value != null && !Json.string(value).isBlank())
            lines.add(indent + label + ": " + Json.string(value));
    }
}
