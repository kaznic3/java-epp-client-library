package kz.newt.eppclient.web.desktop;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Restricts the already authenticated EPP workbench to the browser opened by this process. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public final class LocalAccessFilter extends OncePerRequestFilter {
    private static final String COOKIE_NAME = "EPP_LOCAL_SESSION";

    private final String bootstrapToken = randomToken();
    private final String sessionToken = randomToken();
    private final ApplicationEventPublisher events;

    public LocalAccessFilter(ApplicationEventPublisher events) {
        this.events = events;
    }

    /** Published when a second launch asks this running app to open its window again. */
    record ReopenRequested() {}

    /** Published by the page's unload beacon; Vaadin itself notices a closed tab much later. */
    record WindowClosed(String uiId) {}

    static final String WINDOW_CLOSED_PATH = "/local/window-closed";

    String bootstrapPath() {
        return "/open/" + bootstrapToken;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");

        String contextPath = request.getContextPath();
        String path = request.getRequestURI().substring(contextPath.length());
        if (path.equals(bootstrapPath())) {
            ResponseCookie cookie =
                    ResponseCookie.from(COOKIE_NAME, sessionToken)
                            .httpOnly(true)
                            .sameSite("Strict")
                            .path(contextPath.isEmpty() ? "/" : contextPath)
                            .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
            response.sendRedirect(contextPath + '/');
            return;
        }
        if (path.equals(SingleInstance.REOPEN_PATH)) {
            // Only a local launcher sends this: browsers add Origin and preflight custom headers.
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
        if (!authenticated(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("Open this application with the local launcher.");
            return;
        }
        if (path.equals(WINDOW_CLOSED_PATH)) {
            String uiId = request.getParameter("ui");
            if ("POST".equals(request.getMethod()) && uiId != null && uiId.matches("\\d{1,9}"))
                events.publishEvent(new WindowClosed(uiId));
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean authenticated(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return false;
        byte[] expected = sessionToken.getBytes(StandardCharsets.US_ASCII);
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())
                    && MessageDigest.isEqual(
                            expected, cookie.getValue().getBytes(StandardCharsets.US_ASCII))) {
                return true;
            }
        }
        return false;
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
