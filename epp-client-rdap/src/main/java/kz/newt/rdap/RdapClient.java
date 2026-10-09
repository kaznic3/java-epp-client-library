package kz.newt.rdap;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import kz.newt.eppclient.command.DomainNames;

/**
 * RDAP client: RFC 7480 HTTP usage (GET, {@code Accept: application/rdap+json}, redirects
 * followed), RFC 7482 query paths and RFC 7484 bootstrap when no base URL is configured. It lets a
 * registrar check what the registry publishes after an EPP change, for example the domain status or
 * a contact's disclosure.
 */
public final class RdapClient {
    public static final String MEDIA_TYPE = "application/rdap+json";

    private final HttpClient http;
    private final URI baseUrl;
    private final Duration timeout;
    private RdapBootstrap bootstrap;

    /**
     * @param baseUrl RDAP service root such as {@code https://rdap.nic.kz/}; null to bootstrap
     */
    public RdapClient(URI baseUrl, Duration timeout) {
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.baseUrl = baseUrl == null ? null : withSlash(baseUrl);
        http =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build();
    }

    /** One RDAP answer: HTTP status, parsed JSON (null if not JSON) and the raw body. */
    public record Response(URI uri, int status, Object json, String body) {
        public boolean found() {
            return status == 200;
        }
    }

    /** RFC 7482 3.1.3 domain lookup; a U-label name is sent in A-label form. */
    public Response domain(String name) throws IOException, InterruptedException {
        String ascii = DomainNames.normalize(name, "domain name");
        return get(base(ascii), "domain/" + ascii);
    }

    /** RFC 7482 3.1.4 nameserver lookup. */
    public Response nameserver(String name) throws IOException, InterruptedException {
        String ascii = DomainNames.normalize(name, "nameserver");
        return get(base(ascii), "nameserver/" + ascii);
    }

    /** RFC 7482 3.1.5 entity (contact or registrar) lookup by handle. */
    public Response entity(String handle) throws IOException, InterruptedException {
        return get(configuredBase(), "entity/" + segment(handle));
    }

    /** RFC 7482 3.1.6 help: server policy and notices. */
    public Response help() throws IOException, InterruptedException {
        return get(configuredBase(), "help");
    }

    /** RFC 7482 3.2.1 domain search by name pattern, e.g. {@code vlad*.edu.kz}. */
    public Response searchDomains(String pattern) throws IOException, InterruptedException {
        return get(configuredBase(), "domains?name=" + query(pattern));
    }

    /** RFC 7482 3.2.2 nameserver search by name pattern. */
    public Response searchNameservers(String pattern) throws IOException, InterruptedException {
        return get(configuredBase(), "nameservers?name=" + query(pattern));
    }

    /** RFC 7482 3.2.3 entity search by full name pattern. */
    public Response searchEntities(String fullName) throws IOException, InterruptedException {
        return get(configuredBase(), "entities?fn=" + query(fullName));
    }

    private Response get(URI base, String relative) throws IOException, InterruptedException {
        URI uri = base.resolve(relative);
        HttpRequest request =
                HttpRequest.newBuilder(uri)
                        .timeout(timeout)
                        .header("Accept", MEDIA_TYPE)
                        .GET()
                        .build();
        HttpResponse<String> response =
                http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        Object json;
        try {
            json = response.body().isBlank() ? null : Json.parse(response.body());
        } catch (IllegalArgumentException exception) {
            json = null;
        }
        return new Response(uri, response.statusCode(), json, response.body());
    }

    private URI base(String asciiName) throws IOException, InterruptedException {
        if (baseUrl != null) return baseUrl;
        if (bootstrap == null) {
            HttpRequest request =
                    HttpRequest.newBuilder(RdapBootstrap.IANA_DNS).timeout(timeout).GET().build();
            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200)
                throw new IOException("IANA RDAP bootstrap returned HTTP " + response.statusCode());
            bootstrap = RdapBootstrap.parse(response.body());
        }
        List<URI> urls = bootstrap.baseUrls(asciiName);
        if (urls.isEmpty())
            throw new IOException(
                    "IANA bootstrap has no RDAP service for "
                            + asciiName
                            + "; set rdap.baseUrl to the registry RDAP address");
        return urls.getFirst();
    }

    private URI configuredBase() {
        if (baseUrl == null)
            throw new IllegalStateException(
                    "Entity, help and search queries need rdap.baseUrl (no bootstrap by handle)");
        return baseUrl;
    }

    private static String segment(String value) {
        String text = Objects.requireNonNull(value, "handle").trim();
        if (text.isEmpty()) throw new IllegalArgumentException("handle is required");
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String query(String value) {
        String text = Objects.requireNonNull(value, "pattern").trim();
        if (text.isEmpty()) throw new IllegalArgumentException("search pattern is required");
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("%2A", "*");
    }

    private static URI withSlash(URI uri) {
        String text = uri.toString();
        return text.endsWith("/") ? uri : URI.create(text + "/");
    }
}
