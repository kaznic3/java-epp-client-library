package kz.newt.eppclient.xml;

import java.util.List;
import kz.newt.eppclient.profile.EppGreeting;

public final class EppObjectUris {
    private EppObjectUris() {}

    public static String forOperation(String operation) {
        return switch (operation.substring(0, operation.indexOf(':'))) {
            case "contact" -> ContactWire.CONTACT;
            case "domain" -> DomainWire.DOMAIN;
            case "host" -> HostWire.HOST;
            default -> null;
        };
    }

    public static List<String> supported(EppGreeting greeting) {
        return List.of(ContactWire.CONTACT, DomainWire.DOMAIN, HostWire.HOST).stream()
                .filter(greeting.objectUris()::contains)
                .toList();
    }
}
