package kz.newt.rdap;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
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
    /** Media type sent in the Accept header. */
    public static final String MEDIA_TYPE = "application/rdap+json";

    /** Largest response body read, 8 MiB. */
    public static final int MAX_RESPONSE_BYTES = 8 * 1024 * 1024;

    /** Largest number of redirects followed for one request. */
    public static final int MAX_REDIRECTS = 5;

    private final RdapHttp transport;
    private final URI baseUrl;
    private RdapBootstrap bootstrap;

    /**
     * Creates a client for one RDAP service, or one that locates the service by bootstrap.
     *
     * @param baseUrl RDAP service root such as {@code https://rdap.nic.kz/}; null to bootstrap
     * @param timeout non-null connect and request timeout
     * @throws NullPointerException if timeout is null
     * @throws IllegalArgumentException if baseUrl is not an HTTPS URL
     */
    public RdapClient(URI baseUrl, Duration timeout) {
        this(baseUrl, timeout, false);
    }

    /**
     * Creates a client with an optional same-origin policy for public gateways.
     *
     * @param baseUrl explicit HTTPS service root; required for restricted mode
     * @param timeout positive timeout; a total redirect deadline in restricted mode
     * @param sameOriginOnly reject redirects to another HTTPS origin
     * @throws IllegalArgumentException if the URL or timeout is invalid
     * @throws NullPointerException if timeout is null
     */
    public RdapClient(URI baseUrl, Duration timeout, boolean sameOriginOnly) {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isZero() || timeout.isNegative() || timeout.compareTo(Duration.ofDays(1)) > 0)
            throw new IllegalArgumentException("Timeout must be positive and at most one day");
        this.baseUrl = baseUrl == null ? null : RdapUris.serviceBase(baseUrl);
        if (sameOriginOnly && this.baseUrl == null)
            throw new IllegalArgumentException("Restricted lookup requires an explicit base URL");
        transport = new RdapHttp(timeout, sameOriginOnly ? this.baseUrl : null);
    }

    /**
     * One RDAP answer: HTTP status, parsed JSON (null if not JSON) and the raw body.
     *
     * @param uri final URI of the answer after redirects
     * @param status HTTP status code returned by the server
     * @param json parsed JSON body, or null when the body is empty or not JSON
     * @param body raw response body as text
     */
    public record Response(URI uri, int status, Object json, String body) {
        /**
         * Tells whether the server returned the requested object.
         *
         * @return true for HTTP 200
         */
        public boolean found() {
            return status == 200;
        }
    }

    /**
     * RFC 7482 3.1.3 domain lookup; a U-label name is sent in A-label form.
     *
     * @param name Unicode or ASCII domain name
     * @return server answer, including 404 for an unknown domain
     * @throws IllegalArgumentException if the name is invalid
     * @throws IOException if the request or the bootstrap fails, or no service covers the name
     * @throws InterruptedException if the calling thread is interrupted
     */
    public Response domain(String name) throws IOException, InterruptedException {
        String ascii = DomainNames.normalize(name, "domain name");
        return get(base(ascii), "domain/" + ascii);
    }

    /**
     * RFC 7482 3.1.4 nameserver lookup.
     *
     * @param name Unicode or ASCII host name
     * @return server answer, including 404 for an unknown host
     * @throws IllegalArgumentException if the name is invalid
     * @throws IOException if the request or the bootstrap fails, or no service covers the name
     * @throws InterruptedException if the calling thread is interrupted
     */
    public Response nameserver(String name) throws IOException, InterruptedException {
        String ascii = DomainNames.normalize(name, "nameserver");
        return get(base(ascii), "nameserver/" + ascii);
    }

    /**
     * RFC 7482 3.1.5 entity (contact or registrar) lookup by handle.
     *
     * @param handle nonblank entity handle; it is URL-encoded
     * @return server answer, including 404 for an unknown handle
     * @throws IllegalStateException if no base URL is configured
     * @throws IllegalArgumentException if the handle is blank
     * @throws IOException if the request fails
     * @throws InterruptedException if the calling thread is interrupted
     */
    public Response entity(String handle) throws IOException, InterruptedException {
        return get(configuredBase(), "entity/" + segment(handle));
    }

    /**
     * RFC 7482 3.1.6 help: server policy and notices.
     *
     * @return server answer
     * @throws IllegalStateException if no base URL is configured
     * @throws IOException if the request fails
     * @throws InterruptedException if the calling thread is interrupted
     */
    public Response help() throws IOException, InterruptedException {
        return get(configuredBase(), "help");
    }

    /**
     * RFC 7482 3.2.1 domain search by name pattern such as {@code vlad*.edu.kz}.
     *
     * @param pattern nonblank name pattern; * is kept as the wildcard
     * @return server answer; many registries refuse searches
     * @throws IllegalStateException if no base URL is configured
     * @throws IllegalArgumentException if the pattern is blank
     * @throws IOException if the request fails
     * @throws InterruptedException if the calling thread is interrupted
     */
    public Response searchDomains(String pattern) throws IOException, InterruptedException {
        return get(configuredBase(), "domains?name=" + query(pattern));
    }

    private Response get(URI base, String relative) throws IOException, InterruptedException {
        HttpResponse<String> response = transport.request(base.resolve(relative));
        Object json;
        try {
            json = response.body().isBlank() ? null : Json.parse(response.body());
        } catch (IllegalArgumentException exception) {
            json = null;
        }
        return new Response(response.uri(), response.statusCode(), json, response.body());
    }

    private URI base(String asciiName) throws IOException, InterruptedException {
        if (baseUrl != null) return baseUrl;
        if (bootstrap == null) {
            HttpResponse<String> response = transport.request(RdapBootstrap.IANA_DNS);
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
}
