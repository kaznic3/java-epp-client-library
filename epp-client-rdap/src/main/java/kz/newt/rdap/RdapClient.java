package kz.newt.rdap;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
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
    public static final int MAX_RESPONSE_BYTES = 8 * 1024 * 1024;
    public static final int MAX_REDIRECTS = 5;

    private final HttpClient http;
    private final URI baseUrl;
    private final Duration timeout;
    private RdapBootstrap bootstrap;

    /**
     * @param baseUrl RDAP service root such as {@code https://rdap.nic.kz/}; null to bootstrap
     */
    public RdapClient(URI baseUrl, Duration timeout) {
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.baseUrl = baseUrl == null ? null : serviceBase(baseUrl);
        http =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NEVER)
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
        HttpResponse<String> response = request(base.resolve(relative));
        Object json;
        try {
            json = response.body().isBlank() ? null : Json.parse(response.body());
        } catch (IllegalArgumentException exception) {
            json = null;
        }
        return new Response(response.uri(), response.statusCode(), json, response.body());
    }

    /** All HTTP paths, including bootstrap and redirect bodies, share the same byte limit. */
    private HttpResponse<String> request(URI initial) throws IOException, InterruptedException {
        URI uri = requireHttps(initial);
        var visited = new HashSet<URI>();
        for (int redirects = 0; ; redirects++) {
            if (!visited.add(uri)) throw new IOException("RDAP redirect loop");
            HttpRequest request =
                    HttpRequest.newBuilder(uri)
                            .timeout(timeout)
                            .header("Accept", MEDIA_TYPE + ", application/json")
                            .header("Accept-Encoding", "identity")
                            .GET()
                            .build();
            HttpResponse<String> response = http.send(request, ignored -> limitedBody());
            if (!isRedirect(response.statusCode())) return response;
            if (redirects >= MAX_REDIRECTS)
                throw new IOException("RDAP exceeded " + MAX_REDIRECTS + " redirects");
            String location =
                    response.headers()
                            .firstValue("Location")
                            .orElseThrow(() -> new IOException("RDAP redirect has no Location"));
            try {
                uri = requireHttps(uri.resolve(location));
            } catch (IllegalArgumentException exception) {
                throw new IOException("RDAP redirect must use a valid HTTPS URL", exception);
            }
        }
    }

    private static HttpResponse.BodySubscriber<String> limitedBody() {
        // Enforce while receiving bytes, before ofString can accumulate an oversized response.
        return HttpResponse.BodySubscribers.limiting(
                HttpResponse.BodySubscribers.ofString(StandardCharsets.UTF_8), MAX_RESPONSE_BYTES);
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private URI base(String asciiName) throws IOException, InterruptedException {
        if (baseUrl != null) return baseUrl;
        if (bootstrap == null) {
            HttpResponse<String> response = request(RdapBootstrap.IANA_DNS);
            if (response.statusCode() != 200)
                throw new IOException("IANA RDAP bootstrap returned HTTP " + response.statusCode());
            bootstrap = RdapBootstrap.parse(response.body());
        }
        List<URI> urls = bootstrap.baseUrls(asciiName);
        if (urls.isEmpty())
            throw new IOException(
                    "IANA bootstrap has no HTTPS RDAP service for "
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

    static URI requireHttps(URI uri) {
        Objects.requireNonNull(uri, "RDAP URL");
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null
                || uri.getPort() == 0
                || uri.getPort() > 65_535)
            throw new IllegalArgumentException(
                    "RDAP requires an absolute HTTPS URL without user info or fragment");
        return uri;
    }

    static URI serviceBase(URI uri) {
        requireHttps(uri);
        if (uri.getRawQuery() != null)
            throw new IllegalArgumentException("RDAP base URL must not contain a query");
        String text = uri.toString();
        return text.endsWith("/") ? uri : URI.create(text + "/");
    }
}
