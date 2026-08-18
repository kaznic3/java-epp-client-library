package kz.newt.eppclient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.command.EppCommand;

/** Advertised and login-negotiated EPP capabilities for one session. */
public final class EppCapabilities {
    public record Decision(
            boolean available,
            EppFailureCategory category,
            String message,
            List<String> missingObjectUris,
            List<String> missingExtensionUris) {
        public Decision {
            missingObjectUris = List.copyOf(missingObjectUris);
            missingExtensionUris = List.copyOf(missingExtensionUris);
        }

        static Decision supported() {
            return new Decision(true, null, "", List.of(), List.of());
        }
    }

    private static final List<String> KNOWN_OBJECT_URIS =
            List.of(EppXml.CONTACT_URI, EppXml.DOMAIN_URI, EppXml.HOST_URI);
    private static final Map<String, List<String>> EXTENSION_ALIASES = aliases();

    private final List<String> advertisedObjectUris;
    private final List<String> advertisedExtensionUris;
    private final List<String> selectedObjectUris;
    private final Map<String, String> selectedExtensionUris;
    private final List<String> negotiatedObjectUris;
    private final Map<String, String> negotiatedExtensionUris;

    private EppCapabilities(
            List<String> advertisedObjectUris,
            List<String> advertisedExtensionUris,
            List<String> selectedObjectUris,
            Map<String, String> selectedExtensionUris,
            List<String> negotiatedObjectUris,
            Map<String, String> negotiatedExtensionUris) {
        this.advertisedObjectUris = List.copyOf(advertisedObjectUris);
        this.advertisedExtensionUris = List.copyOf(advertisedExtensionUris);
        this.selectedObjectUris = List.copyOf(selectedObjectUris);
        this.selectedExtensionUris =
                Collections.unmodifiableMap(new LinkedHashMap<>(selectedExtensionUris));
        this.negotiatedObjectUris = List.copyOf(negotiatedObjectUris);
        this.negotiatedExtensionUris =
                Collections.unmodifiableMap(new LinkedHashMap<>(negotiatedExtensionUris));
    }

    public static EppCapabilities advertised(EppGreeting greeting) {
        Objects.requireNonNull(greeting, "greeting");
        List<String> objects =
                KNOWN_OBJECT_URIS.stream().filter(greeting.objectUris()::contains).toList();
        Map<String, String> extensions = selectExtensions(greeting.extensionUris());
        return new EppCapabilities(
                greeting.objectUris(),
                greeting.extensionUris(),
                objects,
                extensions,
                List.of(),
                Map.of());
    }

    /** Freezes the exact URI set sent in a successful login command. */
    public EppCapabilities loginNegotiated() {
        return new EppCapabilities(
                advertisedObjectUris,
                advertisedExtensionUris,
                selectedObjectUris,
                selectedExtensionUris,
                selectedObjectUris,
                selectedExtensionUris);
    }

    /**
     * Refreshes advertised capabilities after hello without silently negotiating newly appeared
     * extensions.
     */
    public EppCapabilities refresh(EppGreeting greeting, boolean loggedIn) {
        EppCapabilities refreshed = advertised(greeting);
        if (!loggedIn) return refreshed;
        List<String> stillNegotiatedObjects =
                negotiatedObjectUris.stream()
                        .filter(refreshed.advertisedObjectUris::contains)
                        .toList();
        Map<String, String> stillNegotiatedExtensions = new LinkedHashMap<>();
        negotiatedExtensionUris.forEach(
                (canonical, exact) -> {
                    if (refreshed.advertisedExtensionUris.contains(exact)) {
                        stillNegotiatedExtensions.put(canonical, exact);
                    }
                });
        return new EppCapabilities(
                refreshed.advertisedObjectUris,
                refreshed.advertisedExtensionUris,
                refreshed.selectedObjectUris,
                refreshed.selectedExtensionUris,
                stillNegotiatedObjects,
                stillNegotiatedExtensions);
    }

    public Decision decision(EppCommand<?> command, boolean requireNegotiated) {
        Objects.requireNonNull(command, "command");
        return decision(
                command.requiredObjectUri(), command.requiredExtensionUris(), requireNegotiated);
    }

    public Decision decision(
            String requiredObject, Set<String> requiredExtensions, boolean requireNegotiated) {
        List<String> objects = requireNegotiated ? negotiatedObjectUris : selectedObjectUris;
        Map<String, String> extensions =
                requireNegotiated ? negotiatedExtensionUris : selectedExtensionUris;
        List<String> missingObjects = new ArrayList<>();
        if (requiredObject != null && !objects.contains(requiredObject))
            missingObjects.add(requiredObject);
        List<String> missingExtensions =
                requiredExtensions.stream().filter(uri -> !extensions.containsKey(uri)).toList();
        if (missingObjects.isEmpty() && missingExtensions.isEmpty()) return Decision.supported();
        String phase = requireNegotiated ? "negotiated at login" : "advertised by greeting";
        StringBuilder message =
                new StringBuilder("Required EPP capability is not ").append(phase).append(':');
        if (!missingObjects.isEmpty()) message.append(" objects=").append(missingObjects);
        if (!missingExtensions.isEmpty()) message.append(" extensions=").append(missingExtensions);
        return new Decision(
                false,
                EppFailureCategory.CAPABILITY,
                message.toString(),
                missingObjects,
                missingExtensions);
    }

    public EppNamespaces namespaces(boolean requireNegotiated) {
        return EppNamespaces.of(
                requireNegotiated ? negotiatedExtensionUris : selectedExtensionUris);
    }

    public List<String> advertisedObjectUris() {
        return advertisedObjectUris;
    }

    public List<String> advertisedExtensionUris() {
        return advertisedExtensionUris;
    }

    public List<String> selectedObjectUris() {
        return selectedObjectUris;
    }

    public Map<String, String> selectedExtensionUris() {
        return selectedExtensionUris;
    }

    public List<String> negotiatedObjectUris() {
        return negotiatedObjectUris;
    }

    public Map<String, String> negotiatedExtensionUris() {
        return negotiatedExtensionUris;
    }

    public static Map<String, List<String>> knownExtensionAliases() {
        return EXTENSION_ALIASES;
    }

    public static Set<String> acceptedUris(String canonicalUri) {
        List<String> aliases = EXTENSION_ALIASES.get(canonicalUri);
        return aliases == null ? Set.of(canonicalUri) : Set.copyOf(aliases);
    }

    private static Map<String, String> selectExtensions(List<String> advertised) {
        Map<String, String> aliasToCanonical = new LinkedHashMap<>();
        EXTENSION_ALIASES.forEach(
                (canonical, aliases) ->
                        aliases.forEach(alias -> aliasToCanonical.put(alias, canonical)));
        Map<String, String> selected = new LinkedHashMap<>();
        for (String exact : advertised) {
            String canonical = aliasToCanonical.get(exact);
            if (canonical != null) selected.putIfAbsent(canonical, exact);
        }
        return selected;
    }

    private static Map<String, List<String>> aliases() {
        Map<String, List<String>> aliases = new LinkedHashMap<>();
        aliases.put(
                EppXml.CONTACT_EXTENSION_URI,
                unique(
                        EppXml.CONTACT_EXTENSION_URI,
                        "http://www.nic.kz/contact-ext-1.0",
                        "http://nic.kz/contact-ext-1.0",
                        "urn:ietf:params:xml:ns:contact-ext-1.0"));
        aliases.put(
                EppXml.SERVER_LOCATION_EXTENSION_URI,
                unique(
                        EppXml.SERVER_LOCATION_EXTENSION_URI,
                        "http://www.nic.kz/srvloc-1.0",
                        "http://nic.kz/srvloc-1.0"));
        aliases.put(
                EppXml.KZ_LAW_EXTENSION_1_URI,
                unique(EppXml.KZ_LAW_EXTENSION_1_URI, "http://www.nic.kz/kz-law-ext-1.0"));
        aliases.put(
                EppXml.KZ_LAW_EXTENSION_2_URI,
                unique(EppXml.KZ_LAW_EXTENSION_2_URI, "http://www.nic.kz/kz-law-ext-2.0"));
        aliases.put(
                EppXml.ACCOUNT_EXTENSION_URI,
                unique(
                        EppXml.ACCOUNT_EXTENSION_URI,
                        "http://nic.kz/account-1.0",
                        "urn:ietf:params:xml:ns:account-1.0"));
        aliases.put(EppXml.RGP_EXTENSION_URI, List.of(EppXml.RGP_EXTENSION_URI));
        aliases.put(EppXml.DNSSEC_EXTENSION_URI, List.of(EppXml.DNSSEC_EXTENSION_URI));
        return Collections.unmodifiableMap(aliases);
    }

    private static List<String> unique(String... values) {
        return List.copyOf(new LinkedHashSet<>(List.of(values)));
    }
}
