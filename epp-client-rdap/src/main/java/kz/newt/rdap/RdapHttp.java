package kz.newt.rdap;

import static kz.newt.rdap.RdapUris.requireHttps;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;

/** HTTP exchange with bounded bodies and explicit HTTPS redirect handling. */
final class RdapHttp {
    private final HttpClient http;
    private final Duration timeout;
    private final URI origin;

    RdapHttp(Duration timeout) {
        this(timeout, null);
    }

    RdapHttp(Duration timeout, URI origin) {
        this(
                timeout,
                origin,
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build());
    }

    RdapHttp(Duration timeout, URI origin, HttpClient http) {
        this.timeout = timeout;
        this.origin = origin;
        this.http = http;
    }

    /** All HTTP paths, including bootstrap and redirect bodies, share the same byte limit. */
    HttpResponse<String> request(URI initial) throws IOException, InterruptedException {
        URI uri = requireHttps(initial);
        long deadline = System.nanoTime() + timeout.toNanos();
        var visited = new HashSet<URI>();
        for (int redirects = 0; ; redirects++) {
            if (!visited.add(uri)) throw new IOException("RDAP redirect loop");
            if (origin != null && !sameOrigin(origin, uri))
                throw new IOException("RDAP redirect leaves the configured HTTPS origin");
            long remaining = deadline - System.nanoTime();
            if (origin != null && remaining <= 0)
                throw new java.net.http.HttpTimeoutException("RDAP total deadline exceeded");
            HttpRequest request =
                    HttpRequest.newBuilder(uri)
                            .timeout(origin == null ? timeout : Duration.ofNanos(remaining))
                            .header("Accept", RdapClient.MEDIA_TYPE + ", application/json")
                            .header("Accept-Encoding", "identity")
                            .GET()
                            .build();
            HttpResponse<String> response;
            if (origin == null) {
                response = http.send(request, ignored -> limitedBody());
            } else {
                var pending = http.sendAsync(request, ignored -> limitedBody());
                try {
                    long bodyBudget = deadline - System.nanoTime();
                    if (bodyBudget <= 0) throw new java.util.concurrent.TimeoutException();
                    response = pending.get(bodyBudget, java.util.concurrent.TimeUnit.NANOSECONDS);
                } catch (java.util.concurrent.TimeoutException exception) {
                    pending.cancel(true);
                    throw new java.net.http.HttpTimeoutException("RDAP total deadline exceeded");
                } catch (InterruptedException exception) {
                    pending.cancel(true);
                    throw exception;
                } catch (java.util.concurrent.ExecutionException exception) {
                    if (exception.getCause() instanceof IOException io) throw io;
                    throw new IOException("RDAP request failed", exception.getCause());
                }
            }
            if (!isRedirect(response.statusCode())) return response;
            if (redirects >= RdapClient.MAX_REDIRECTS)
                throw new IOException("RDAP exceeded " + RdapClient.MAX_REDIRECTS + " redirects");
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
        // The byte limit applies during reception, before ofString can accumulate an oversized
        // response.
        return HttpResponse.BodySubscribers.limiting(
                HttpResponse.BodySubscribers.ofString(StandardCharsets.UTF_8),
                RdapClient.MAX_RESPONSE_BYTES);
    }

    private static boolean sameOrigin(URI left, URI right) {
        return left.getScheme().equalsIgnoreCase(right.getScheme())
                && left.getHost().equalsIgnoreCase(right.getHost())
                && (left.getPort() == -1 ? 443 : left.getPort())
                        == (right.getPort() == -1 ? 443 : right.getPort());
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }
}
