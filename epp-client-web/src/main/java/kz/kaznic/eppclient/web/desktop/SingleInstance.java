package kz.kaznic.eppclient.web.desktop;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import javax.swing.JOptionPane;

/**
 * Coordinates a single application instance. A repeated launch requests window activation from the
 * running instance, avoiding an HTTP port conflict reported by the Windows launcher as "Failed to
 * launch JVM".
 *
 * <p>The running instance holds an exclusive lock on {@code instance.lock} in its settings
 * directory. Only when another process holds that lock is the HTTP port asked to reopen the window;
 * a launch that gets the lock and finds the port taken reports the port as busy, so a program that
 * only imitates the reopen answer cannot silently stop the application.
 */
public final class SingleInstance {
    static final String REOPEN_PATH = "/local/reopen";
    static final String REOPEN_HEADER = "X-EPP-Reopen";
    static final String LOCK_FILE = "instance.lock";
    private static final int DEFAULT_PORT = 8080;

    /** How long a launch waits for an instance that holds the lock but does not answer yet. */
    private static final Duration LOCK_WAIT = Duration.ofSeconds(3);

    /** Held while the application runs; the operating system releases it when the process ends. */
    private static FileChannel instanceLock;

    public enum Result {
        /** The HTTP port is available for application startup. */
        FREE,
        /**
         * The existing application instance activated its browser window, or is still starting and
         * opens one when ready.
         */
        REOPENED,
        /** Another program holds the port. */
        PORT_BUSY
    }

    private enum Lock {
        /** This process holds the instance lock. */
        OWNED,
        /** Another running instance holds it. */
        ELSEWHERE,
        /** The lock file cannot be used; the port alone decides. */
        UNAVAILABLE
    }

    private SingleInstance() {}

    public static Result handOver(String[] args) {
        return handOver(port(args), settingsDirectory().resolve(LOCK_FILE), LOCK_WAIT);
    }

    /**
     * Takes the instance lock or, when another process holds it, asks that instance to reopen its
     * window on {@code port}.
     */
    static Result handOver(int port, Path lockFile, Duration lockWait) {
        Lock lock = lock(lockFile);
        if (lock == Lock.ELSEWHERE) {
            Result running = reopen(port);
            if (running != null) return running;
            // Nothing answers yet: the instance is starting and opens its own window when ready,
            // or it is exiting and releases the lock in a moment.
            long deadline = System.nanoTime() + lockWait.toNanos();
            while (lock == Lock.ELSEWHERE && System.nanoTime() - deadline < 0) {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return Result.REOPENED;
                }
                lock = lock(lockFile);
            }
            if (lock == Lock.ELSEWHERE) return Result.REOPENED;
        }
        if (lock == Lock.UNAVAILABLE) {
            // Without the lock the port alone decides, as before the lock existed.
            Result running = reopen(port);
            return running == null ? Result.FREE : running;
        }
        if (!listening(port)) return Result.FREE;
        release();
        return Result.PORT_BUSY;
    }

    /** Releases the instance lock early; normally it is held until the process ends. */
    static synchronized void release() {
        if (instanceLock == null) return;
        try {
            instanceLock.close();
        } catch (IOException ignored) {
            // The operating system releases the lock with the process.
        }
        instanceLock = null;
    }

    private static synchronized Lock lock(Path lockFile) {
        if (instanceLock != null) return Lock.OWNED;
        FileChannel channel;
        try {
            Files.createDirectories(lockFile.toAbsolutePath().getParent());
            channel =
                    FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        } catch (IOException | RuntimeException unavailable) {
            return Lock.UNAVAILABLE;
        }
        try {
            FileLock lock = channel.tryLock();
            if (lock != null) {
                instanceLock = channel;
                return Lock.OWNED;
            }
        } catch (OverlappingFileLockException heldInThisProcess) {
            // Another channel of this JVM holds it: treated as another instance.
        } catch (IOException | RuntimeException unavailable) {
            closeQuietly(channel);
            return Lock.UNAVAILABLE;
        }
        closeQuietly(channel);
        return Lock.ELSEWHERE;
    }

    /** Asks the running instance to open its window; null when nothing listens on {@code port}. */
    private static Result reopen(int port) {
        if (port < 1 || port > 65535) return null;
        HttpRequest request =
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + REOPEN_PATH))
                        .timeout(Duration.ofSeconds(3))
                        .header(REOPEN_HEADER, "1")
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build();
        try (HttpClient http =
                HttpClient.newBuilder().connectTimeout(Duration.ofMillis(800)).build()) {
            int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            return status == 204 ? Result.REOPENED : Result.PORT_BUSY;
        } catch (ConnectException | HttpConnectTimeoutException nothingListening) {
            return null;
        } catch (IOException otherProgram) {
            return Result.PORT_BUSY;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return Result.REOPENED;
        }
    }

    /** Whether a program accepts connections on {@code 127.0.0.1:port}. */
    private static boolean listening(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 800);
            return true;
        } catch (IOException | IllegalArgumentException nothingListening) {
            return false;
        }
    }

    private static void closeQuietly(FileChannel channel) {
        try {
            channel.close();
        } catch (IOException ignored) {
            // Nothing is locked through this channel.
        }
    }

    /**
     * Reports a conflicting process on the HTTP port; displays a dialog in desktop environments.
     */
    public static void reportBusyPort(String[] args) {
        String message =
                "Порт "
                        + port(args)
                        + " занят другим приложением. Запуск EPP Client невозможен.\n"
                        + "Для запуска требуется освобождение порта или параметр"
                        + " --server.port=<другой порт>.";
        System.err.println(message);
        if (!GraphicsEnvironment.isHeadless())
            JOptionPane.showMessageDialog(null, message, "EPP Client", JOptionPane.ERROR_MESSAGE);
    }

    private static int port(String[] args) {
        String value = System.getProperty("server.port");
        for (String arg : args) {
            if (arg.startsWith("--server.port=")) value = arg.substring("--server.port=".length());
        }
        try {
            return value == null ? DEFAULT_PORT : Integer.parseInt(value.trim());
        } catch (NumberFormatException invalid) {
            return DEFAULT_PORT;
        }
    }

    /**
     * The settings directory ({@code private-input}), resolved before Spring starts by the same
     * rules as {@code EppConnectionService}: {@code epp.configDirectory}, then {@code
     * epp.packageRoot}, then the working directory or its parent.
     */
    static Path settingsDirectory() {
        String override = System.getProperty("epp.configDirectory", "").trim();
        if (!override.isEmpty()) return Path.of(override).toAbsolutePath().normalize();
        String packageRoot = System.getProperty("epp.packageRoot", "").trim();
        if (!packageRoot.isEmpty())
            return Path.of(packageRoot).toAbsolutePath().normalize().resolve("private-input");
        Path cwd = Path.of("").toAbsolutePath().normalize();
        Path here = cwd.resolve("private-input");
        if (Files.isDirectory(here)) return here;
        Path parent = cwd.resolve("..").resolve("private-input").normalize();
        return Files.isDirectory(parent) ? parent : here;
    }
}
