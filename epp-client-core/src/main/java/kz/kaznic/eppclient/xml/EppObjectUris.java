package kz.kaznic.eppclient.xml;

import java.util.List;
import kz.kaznic.eppclient.profile.EppGreeting;

/** Maps operations to the RFC 5731-5733 object namespaces that must be advertised. */
public final class EppObjectUris {
    private EppObjectUris() {}

    /**
     * Finds the object namespace of an object:verb operation.
     *
     * @param operation operation identifier such as domain:create
     * @return contact, domain or host namespace, or null for other objects such as session:poll
     * @throws StringIndexOutOfBoundsException if operation has no colon
     */
    public static String forOperation(String operation) {
        return switch (operation.substring(0, operation.indexOf(':'))) {
            case "contact" -> ContactWire.CONTACT;
            case "domain" -> DomainWire.DOMAIN;
            case "host" -> HostWire.HOST;
            default -> null;
        };
    }

    /**
     * Lists the standard object namespaces the server advertises.
     *
     * @param greeting capabilities advertised before login
     * @return advertised contact, domain and host namespaces in that order
     */
    public static List<String> supported(EppGreeting greeting) {
        return List.of(ContactWire.CONTACT, DomainWire.DOMAIN, HostWire.HOST).stream()
                .filter(greeting.objectUris()::contains)
                .toList();
    }
}
