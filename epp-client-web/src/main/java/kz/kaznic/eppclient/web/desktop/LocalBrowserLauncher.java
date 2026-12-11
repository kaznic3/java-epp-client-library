package kz.kaznic.eppclient.web.desktop;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Opens the local workbench after the embedded server is ready. */
@Component
public final class LocalBrowserLauncher {
    private static final Logger LOGGER = LoggerFactory.getLogger(LocalBrowserLauncher.class);

    private final boolean enabled;
    private final String browser;
    private final int port;
    private final LocalAccessFilter access;

    public LocalBrowserLauncher(
            @Value("${app.open-browser:true}") boolean enabled,
            @Value("${app.browser:}") String browser,
            @Value("${server.port:8080}") int port,
            LocalAccessFilter access) {
        this.enabled = enabled;
        this.browser = browser.trim();
        this.port = port;
        this.access = access;
    }

    /** Reactivates the existing browser window in response to a repeated application launch. */
    @EventListener(LocalAccessFilter.ReopenRequested.class)
    public void reopen() {
        open();
    }

    /**
     * Opens the single-use bootstrap link on the random {@code .localhost} host of {@link
     * LocalAccessFilter}; each call takes the token that is current at that moment.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void open() {
        if (!enabled) return;
        URI localPage = URI.create("http://" + access.host() + ":" + port + access.bootstrapPath());
        if (!browser.isEmpty()) {
            try {
                new ProcessBuilder(browser, localPage.toString()).start();
                return;
            } catch (IOException | RuntimeException failure) {
                // The URL carries the access token, so neither it nor the command is logged.
                LOGGER.warn("app.browser could not be started; using the system default browser");
            }
        }
        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(localPage);
                return;
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.debug("Java Desktop could not open the local browser", failure);
        }
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
            try {
                new ProcessBuilder(
                                "rundll32.exe", "url.dll,FileProtocolHandler", localPage.toString())
                        .start();
                return;
            } catch (IOException failure) {
                LOGGER.debug("Windows URL handler could not open the local browser", failure);
            }
        }
        LOGGER.warn("Desktop browser is unavailable; restart from an interactive Windows session");
    }
}
