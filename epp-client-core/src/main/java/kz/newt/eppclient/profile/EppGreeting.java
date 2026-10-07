package kz.newt.eppclient.profile;

import java.util.List;
import java.util.Set;

/** Capabilities advertised by the server before login. */
public record EppGreeting(
        String serverId,
        Set<String> versions,
        Set<String> languages,
        Set<String> objectUris,
        Set<String> extensionUris) {
    public EppGreeting {
        serverId = serverId == null ? "" : serverId;
        versions = Set.copyOf(versions);
        languages = Set.copyOf(languages);
        objectUris = Set.copyOf(objectUris);
        extensionUris = Set.copyOf(extensionUris);
    }

    public List<String> allUris() {
        return java.util.stream.Stream.concat(objectUris.stream(), extensionUris.stream()).toList();
    }
}
