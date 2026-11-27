package kz.newt.eppclient.web.desktop;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import javax.swing.JOptionPane;

/**
 * Coordinates a single application instance. A repeated launch requests window activation from the
 * running instance, avoiding an HTTP port conflict reported by the Windows launcher as "Failed to
 * launch JVM".
 */
public final class SingleInstance {
    static final String REOPEN_PATH = "/local/reopen";
    static final String REOPEN_HEADER = "X-EPP-Reopen";
    private static final int DEFAULT_PORT = 8080;

    public enum Result {
        /** The HTTP port is available for application startup. */
        FREE,
        /** The existing application instance activated its browser window. */
        REOPENED,
        /** Another program holds the port. */
        PORT_BUSY
    }

    private SingleInstance() {}

    public static Result handOver(String[] args) {
        int port = port(args);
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
            return Result.FREE;
        } catch (IOException otherProgram) {
            return Result.PORT_BUSY;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return Result.FREE;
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
}
