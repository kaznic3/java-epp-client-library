package kz.newt.rdap;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * RFC 7484 bootstrap registry for domain names ({@code dns.json} published by IANA). The longest
 * matching label suffix determines the service. Only HTTPS services are eligible under the client's
 * security policy.
 */
public final class RdapBootstrap {
    /** IANA bootstrap file for domain names. */
    public static final URI IANA_DNS = URI.create("https://data.iana.org/rdap/dns.json");

    private final List<Service> services;

    private record Service(List<String> labels, List<URI> urls) {}

    private RdapBootstrap(List<Service> services) {
        this.services = List.copyOf(services);
    }

    /**
     * Reads an RFC 7484 bootstrap file; insecure or malformed service URLs are skipped.
     *
     * @param json content of dns.json
     * @return bootstrap registry
     * @throws IllegalArgumentException if the text is not valid JSON
     */
    public static RdapBootstrap parse(String json) {
        Map<String, Object> root = Json.object(Json.parse(json));
        List<Service> services = new ArrayList<>();
        for (Object entry : Json.array(root.get("services"))) {
            List<Object> pair = Json.array(entry);
            if (pair.size() < 2) continue;
            List<String> labels =
                    Json.array(pair.get(0)).stream()
                            .map(Json::string)
                            .map(value -> value.toLowerCase(Locale.ROOT))
                            .toList();
            List<URI> urls = new ArrayList<>();
            for (Object url : Json.array(pair.get(1))) {
                try {
                    urls.add(RdapUris.serviceBase(URI.create(Json.string(url))));
                } catch (IllegalArgumentException exception) {
                    // Insecure or malformed endpoints are excluded; plaintext fallback is disabled.
                }
            }
            services.add(new Service(labels, List.copyOf(urls)));
        }
        return new RdapBootstrap(services);
    }

    /**
     * Base URLs for an A-label domain name; empty when no service covers it.
     *
     * @param asciiDomain domain name in ASCII form
     * @return HTTPS service roots of the longest matching label
     */
    public List<URI> baseUrls(String asciiDomain) {
        String name = asciiDomain.toLowerCase(Locale.ROOT);
        String bestLabel = null;
        List<URI> best = List.of();
        for (Service service : services) {
            for (String label : service.labels()) {
                boolean matches = name.equals(label) || name.endsWith("." + label);
                if (matches && (bestLabel == null || label.length() > bestLabel.length())) {
                    bestLabel = label;
                    best = service.urls();
                }
            }
        }
        return best;
    }
}
