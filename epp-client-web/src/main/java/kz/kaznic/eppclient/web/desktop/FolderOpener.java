package kz.kaznic.eppclient.web.desktop;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Shows a settings file or folder in the system file manager. The web UI runs on the same computer
 * as this server, so the window opens on the user's desktop.
 */
public final class FolderOpener {
    private FolderOpener() {}

    /**
     * Opens {@code folder}; with an existing {@code file} inside it, Explorer highlights the file.
     */
    public static void reveal(Path folder, Path file) throws IOException {
        Files.createDirectories(folder);
        boolean windows =
                System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
        if (windows) {
            if (file != null && Files.isRegularFile(file))
                new ProcessBuilder("explorer.exe", "/select,", file.toString()).start();
            else new ProcessBuilder("explorer.exe", folder.toString()).start();
            return;
        }
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN))
            Desktop.getDesktop().open(folder.toFile());
        else throw new IOException("Файловый менеджер недоступен");
    }
}
