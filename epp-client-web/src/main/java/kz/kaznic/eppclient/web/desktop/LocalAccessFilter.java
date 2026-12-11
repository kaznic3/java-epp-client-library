package kz.kaznic.eppclient.web.desktop;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Restricts the already authenticated EPP workbench to the browser opened by this process.
 *
 * <p>The browser is sent to a random host name under {@code .localhost}, which browsers resolve to
 * the loopback address. Cookies are scoped by host name but not by port, so a cookie for {@code
 * 127.0.0.1} would also reach every other local server; the random name keeps the session cookie
 * for this process only. Every request except the launcher's {@code /local/reopen} must name that
 * host, which also rejects DNS rebinding. The bootstrap link is single-use: it sets the session
 * cookie once and is then replaced.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public final class LocalAccessFilter extends OncePerRequestFilter {
    private static final String COOKIE_NAME = "EPP_LOCAL_SESSION";
    private static final String BOOTSTRAP_PREFIX = "/open/";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String host = randomHost();
    private final AtomicReference<String> bootstrapToken = new AtomicReference<>(randomToken());
    private final String sessionToken = randomToken();
    private final ApplicationEventPublisher events;

    public LocalAccessFilter(ApplicationEventPublisher events) {
        this.events = events;
    }

    /** Requests browser window activation from the running instance after a repeated launch. */
    record ReopenRequested() {}

    /** Reports page closure through an unload beacon before Vaadin heartbeat cleanup. */
    record WindowClosed(String uiId) {}

    static final String WINDOW_CLOSED_PATH = "/local/window-closed";

    /** Random host name of this process, {@code epp-<16 hex digits>.localhost}. */
    String host() {
        return host;
    }

    /**
     * Path of the current single-use bootstrap link. A successful bootstrap replaces the token, so
     * each browser launch gets a fresh link and a used or old one is refused.
     */
    String bootstrapPath() {
        return BOOTSTRAP_PREFIX + bootstrapToken.get();
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        // Only directives that cannot break Vaadin's inline scripts and styles.
        response.setHeader(
                "Content-Security-Policy",
                "frame-ancestors 'none'; base-uri 'self'; object-src 'none'; form-action 'self'");

        String contextPath = request.getContextPath();
        String path = request.getRequestURI().substring(contextPath.length());
        if (path.equals(SingleInstance.REOPEN_PATH)) {
            // Only a local launcher sends this: browsers add Origin and preflight custom headers.
            // The launcher connects to 127.0.0.1, so the host name is not checked here.
            if ("POST".equals(request.getMethod())
                    && request.getHeader(SingleInstance.REOPEN_HEADER) != null
                    && request.getHeader(HttpHeaders.ORIGIN) == null) {
                events.publishEvent(new ReopenRequested());
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            } else {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }
        if (!host.equals(hostName(request.getHeader(HttpHeaders.HOST)))) {
            deny(response);
            return;
        }
        if (path.startsWith(BOOTSTRAP_PREFIX)) {
            if (redeem(path.substring(BOOTSTRAP_PREFIX.length()))) {
                ResponseCookie cookie =
                        ResponseCookie.from(COOKIE_NAME, sessionToken)
                                .httpOnly(true)
                                .sameSite("Strict")
                                .path(contextPath.isEmpty() ? "/" : contextPath)
                                .build();
                response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
                response.sendRedirect(contextPath + '/');
            } else if (authenticated(request)) {
                // An old link in a browser that already has the session: nothing to grant.
                response.sendRedirect(contextPath + '/');
            } else {
                deny(response);
            }
            return;
        }
        if (!authenticated(request)) {
            deny(response);
            return;
        }
        if (path.equals(WINDOW_CLOSED_PATH)) {
            // Browsers send Origin with a POST; a page of another origin is refused.
            String origin = request.getHeader(HttpHeaders.ORIGIN);
            if (!"POST".equals(request.getMethod())
                    || (origin != null && !host.equals(originHost(origin)))) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            String uiId = request.getParameter("ui");
            if (uiId != null && uiId.matches("\\d{1,9}"))
                events.publishEvent(new WindowClosed(uiId));
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }
        chain.doFilter(request, response);
    }

    /** Accepts the current bootstrap token once and replaces it with a new one. */
    private boolean redeem(String token) {
        String expected = bootstrapToken.get();
        return MessageDigest.isEqual(ascii(expected), ascii(token))
                && bootstrapToken.compareAndSet(expected, randomToken());
    }

    private boolean authenticated(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return false;
        byte[] expected = ascii(sessionToken);
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())
                    && cookie.getValue() != null
                    && MessageDigest.isEqual(expected, ascii(cookie.getValue()))) {
                return true;
            }
        }
        return false;
    }

    private static void deny(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write("Open this application with the local launcher.");
    }

    /** Lower-case host name of a Host header without the port; null for none or an IP literal. */
    private static String hostName(String header) {
        if (header == null || header.startsWith("[")) return null;
        int colon = header.indexOf(':');
        return (colon < 0 ? header : header.substring(0, colon)).trim().toLowerCase(Locale.ROOT);
    }

    /** Lower-case host name of an Origin header; null for {@code null} or a malformed value. */
    private static String originHost(String origin) {
        try {
            String name = URI.create(origin.trim()).getHost();
            return name == null ? null : name.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }

    private static String randomHost() {
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        return "epp-" + HexFormat.of().formatHex(bytes) + ".localhost";
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
