package kz.newt.eppclient;

import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/** Exact extension namespaces selected for one rendered command. */
public final class EppNamespaces {
    private final Map<String, String> values;

    private EppNamespaces(Map<String, String> values) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static EppNamespaces canonical() {
        Map<String, String> values = new LinkedHashMap<>();
        EppCapabilities.knownExtensionAliases().keySet().forEach(uri -> values.put(uri, uri));
        return new EppNamespaces(values);
    }

    public static EppNamespaces of(Map<String, String> values) {
        return new EppNamespaces(Objects.requireNonNull(values, "values"));
    }

    public String uri(String canonicalUri) {
        return values.getOrDefault(canonicalUri, canonicalUri);
    }

    public Map<String, String> asMap() {
        return values;
    }
}
