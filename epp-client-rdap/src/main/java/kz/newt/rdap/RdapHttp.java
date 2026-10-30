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

    RdapHttp(Duration timeout) {
        this.timeout = timeout;
        http =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    /** All HTTP paths, including bootstrap and redirect bodies, share the same byte limit. */
    HttpResponse<String> request(URI initial) throws IOException, InterruptedException {
        URI uri = requireHttps(initial);
        var visited = new HashSet<URI>();
        for (int redirects = 0; ; redirects++) {
            if (!visited.add(uri)) throw new IOException("RDAP redirect loop");
            HttpRequest request =
                    HttpRequest.newBuilder(uri)
                            .timeout(timeout)
                            .header("Accept", RdapClient.MEDIA_TYPE + ", application/json")
                            .header("Accept-Encoding", "identity")
                            .GET()
                            .build();
            HttpResponse<String> response = http.send(request, ignored -> limitedBody());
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
        // Enforce while receiving bytes, before ofString can accumulate an oversized response.
        return HttpResponse.BodySubscribers.limiting(
                HttpResponse.BodySubscribers.ofString(StandardCharsets.UTF_8),
                RdapClient.MAX_RESPONSE_BYTES);
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }
}
