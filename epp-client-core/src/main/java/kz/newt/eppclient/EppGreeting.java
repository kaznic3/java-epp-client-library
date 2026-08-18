package kz.newt.eppclient;

import java.time.Instant;
import java.util.List;

/** Parsed EPP server greeting and advertised capabilities. */
public record EppGreeting(
        String serverId,
        Instant serverDate,
        List<String> versions,
        List<String> languages,
        List<String> objectUris,
        List<String> extensionUris,
        String xml) {
    public EppGreeting {
        versions = List.copyOf(versions);
        languages = List.copyOf(languages);
        objectUris = List.copyOf(objectUris);
        extensionUris = List.copyOf(extensionUris);
    }
}
