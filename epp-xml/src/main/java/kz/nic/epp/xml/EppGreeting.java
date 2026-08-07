package kz.nic.epp.xml;

import java.util.List;

public record EppGreeting(
        String serverId,
        String serverDate,
        List<String> versions,
        List<String> languages,
        List<String> objectUris,
        List<String> extensionUris) {
    public EppGreeting {
        versions = List.copyOf(versions);
        languages = List.copyOf(languages);
        objectUris = List.copyOf(objectUris);
        extensionUris = List.copyOf(extensionUris);
    }
}
