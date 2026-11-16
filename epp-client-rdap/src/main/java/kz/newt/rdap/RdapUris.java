package kz.newt.rdap;

import java.net.URI;
import java.util.Objects;

/** Shared HTTPS and service-root validation for configured and bootstrapped endpoints. */
final class RdapUris {
    private RdapUris() {}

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
