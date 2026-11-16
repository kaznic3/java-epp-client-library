import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Builds a Windows app image from the assembled JAR using the current JDK. */
public final class WindowsPackage {
    private WindowsPackage() {}

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length != 5) {
            throw new IllegalArgumentException(
                    "Expected: build directory, output directory, JAR base name, version, "
                            + "debug launcher");
        }
        if (!System.getProperty("os.name").startsWith("Windows")) {
            throw new IllegalStateException("Build the Windows image on Windows with JDK 25.");
        }
        Path build = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        String jarName = args[2] + ".jar";
        Path jar = build.resolve(jarName);
        Path debugLauncher = Path.of(args[4]).toAbsolutePath().normalize();
        Path jpackage = Path.of(System.getProperty("java.home"), "bin", "jpackage.exe");
        if (!Files.isRegularFile(jar)
                || !Files.isRegularFile(jpackage)
                || !Files.isRegularFile(debugLauncher)) {
            throw new IOException("The application JAR, jpackage or debug launcher is missing.");
        }
        Path image = output.resolve("KazNIC-EPP");
        if (Files.exists(image)) {
            throw new IOException(
                    "The image already exists: "
                            + image
                            + ". Move it elsewhere or choose"
                            + " -Dwindows.package.directory=<directory>.");
        }
        Files.createDirectories(output);
        Path staging = Files.createTempDirectory(build, "jpackage-");
        try {
            Files.copy(jar, staging.resolve(jarName));
            List<String> command =
                    List.of(
                            jpackage.toString(),
                            "--type",
                            "app-image",
                            "--name",
                            "KazNIC-EPP",
                            "--app-version",
                            args[3],
                            "--input",
                            staging.toString(),
                            "--main-jar",
                            jarName,
                            "--dest",
                            output.toString(),
                            "--java-options",
                            "-Depp.packageRoot=$ROOTDIR",
                            "--java-options",
                            "--enable-native-access=ALL-UNNAMED",
                            "--add-launcher",
                            "KazNIC-EPP-Debug=" + debugLauncher);
            int exit = new ProcessBuilder(command).inheritIO().start().waitFor();
            if (exit != 0) throw new IOException("jpackage exited with code " + exit);

            // jpackage marks its output read-only; Maven must still be able to clean target.
            try (var paths = Files.walk(image)) {
                for (Path path : paths.toList()) {
                    Files.setAttribute(path, "dos:readonly", false);
                }
            }
            System.out.println("Ready: " + image.resolve("KazNIC-EPP.exe"));
        } finally {
            // Delete only the temporary input directory created by this invocation.
            if (!staging.getParent().equals(build)) {
                throw new IOException(
                        "Temporary packaging directory is outside the build directory.");
            }
            try (var paths = Files.walk(staging)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }
}
