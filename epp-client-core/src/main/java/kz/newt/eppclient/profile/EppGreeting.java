package kz.newt.eppclient.profile;

import java.util.Set;

/**
 * Capabilities advertised by the server before login.
 *
 * @param serverId Identifier of the EPP server.
 * @param versions EPP protocol versions supported by the server.
 * @param languages Languages supported by the server.
 * @param objectUris Object namespace URIs advertised by the server.
 * @param extensionUris Extension namespace URIs advertised by the server.
 */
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
}
