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
 * Keeps one running copy of the app. A second launch asks the running copy to open its window again
 * instead of failing on the busy port, which the Windows launcher would only report as "Failed to
 * launch JVM".
 */
public final class SingleInstance {
    static final String REOPEN_PATH = "/local/reopen";
    static final String REOPEN_HEADER = "X-EPP-Reopen";
    private static final int DEFAULT_PORT = 8080;

    public enum Result {
        /** Nothing listens on the port: start normally. */
        FREE,
        /** The running app opened its window again: this launch has nothing left to do. */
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

    /** Explains a foreign program on the port in a dialog when a desktop is available. */
    public static void reportBusyPort(String[] args) {
        String message =
                "Порт "
                        + port(args)
                        + " занят другой программой, поэтому EPP Client не может запуститься.\n"
                        + "Закройте эту программу или запустите клиент с параметром"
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
