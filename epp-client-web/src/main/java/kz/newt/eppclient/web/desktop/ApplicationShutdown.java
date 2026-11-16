package kz.newt.eppclient.web.desktop;

import jakarta.annotation.PreDestroy;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;
import kz.newt.eppclient.web.session.EppConnectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Ends the desktop app like a window-based program: from the exit button, or shortly after the last
 * browser window closes. A closing page reports itself with a beacon; a window that vanished
 * without one (crashed browser, killed tab) is dropped once its Vaadin heartbeat goes silent. The
 * grace period covers a page reload, which closes and reopens the window within seconds.
 */
@Component
public final class ApplicationShutdown {
    private static final Logger LOGGER = LoggerFactory.getLogger(ApplicationShutdown.class);
    private static final long GRACE_SECONDS = 30;
    private static final long CHECK_SECONDS = 30;

    /** Five heartbeats (vaadin.heartbeatInterval=30); hidden tabs may slow them to one a minute. */
    private static final long SILENT_MILLIS = 150_000;

    private final EppConnectionService connections;
    private final ConfigurableApplicationContext application;
    private final AtomicBoolean exiting = new AtomicBoolean();
    private final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(
                    task -> {
                        Thread thread = new Thread(task, "epp-window-watch");
                        thread.setDaemon(true);
                        return thread;
                    });

    private final Map<String, LongSupplier> openWindows = new HashMap<>();
    private ScheduledFuture<?> pendingExit;
    private long lastCheck = System.currentTimeMillis();
    private long quietUntil;

    public ApplicationShutdown(
            EppConnectionService connections, ConfigurableApplicationContext application) {
        this.connections = connections;
        this.application = application;
        timer.scheduleWithFixedDelay(
                this::dropSilentWindows, CHECK_SECONDS, CHECK_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * {@code windowId} is the Vaadin UI id; {@code lastHeartbeat} reports when the window was last
     * heard from. Open and close may repeat for the same window.
     */
    public synchronized void windowOpened(String windowId, LongSupplier lastHeartbeat) {
        openWindows.put(windowId, lastHeartbeat);
        if (pendingExit != null) {
            pendingExit.cancel(false);
            pendingExit = null;
        }
    }

    /** Called by the page's unload beacon and by Vaadin's own UI cleanup. */
    public synchronized void windowClosed(String windowId) {
        if (openWindows.remove(windowId) != null) exitWhenNoWindows();
    }

    @EventListener
    void onWindowClosed(LocalAccessFilter.WindowClosed event) {
        windowClosed(event.uiId());
    }

    private synchronized void dropSilentWindows() {
        long now = System.currentTimeMillis();
        // A long gap means the computer slept: give the pages time to send a heartbeat first.
        if (now - lastCheck > 3 * TimeUnit.SECONDS.toMillis(CHECK_SECONDS))
            quietUntil = now + SILENT_MILLIS;
        lastCheck = now;
        if (now < quietUntil || openWindows.isEmpty()) return;
        boolean dropped =
                openWindows
                        .values()
                        .removeIf(heartbeat -> now - heartbeat.getAsLong() > SILENT_MILLIS);
        if (dropped) exitWhenNoWindows();
    }

    private void exitWhenNoWindows() {
        if (openWindows.isEmpty() && pendingExit == null && !exiting.get()) {
            LOGGER.info(
                    "Last window closed; the app stops in {} s unless it reopens", GRACE_SECONDS);
            pendingExit = timer.schedule(this::exit, GRACE_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** Logs out of EPP, stops Spring and ends the process; later calls do nothing. */
    public void exit() {
        if (!exiting.compareAndSet(false, true)) return;
        connections
                .logout()
                .whenComplete(
                        (ignored, failure) ->
                                new Thread(
                                                () -> {
                                                    application.close();
                                                    System.exit(0);
                                                },
                                                "epp-application-exit")
                                        .start());
    }

    @PreDestroy
    void stop() {
        timer.shutdownNow();
    }
}
