import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Builds a Windows app image from the assembled JAR using the current JDK. */
public final class WindowsPackage {
    private static final List<String> TEMPLATES =
            List.of(
                    "connection.example.properties",
                    "accounts/account.example.properties",
                    "profiles/v1.example.properties",
                    "tls/ote.example.properties",
                    "demoinfo/defaults.example.properties");

    private WindowsPackage() {}

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length != 7) {
            throw new IllegalArgumentException(
                    "Expected: build directory, output directory, JAR base name, version, "
                            + "debug launcher, config directory, README");
        }
        if (!System.getProperty("os.name").startsWith("Windows")) {
            throw new IllegalStateException("Build the Windows image on Windows with JDK 25.");
        }
        Path build = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        String jarName = args[2] + ".jar";
        Path jar = build.resolve(jarName);
        Path debugLauncher = Path.of(args[4]).toAbsolutePath().normalize();
        Path config = Path.of(args[5]).toAbsolutePath().normalize();
        Path readme = Path.of(args[6]).toAbsolutePath().normalize();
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
                            + ". Move it elsewhere or choose -Dwindows.package.directory=<directory>.");
        }
        validateResources(config, readme);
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
            prepareImage(image, config, readme);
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

    /** Uses only public templates; local private-input and saved accounts never enter the image. */
    static void prepareImage(Path image, Path config, Path readme) throws IOException {
        validateResources(config, readme);
        Path input = image.resolve("private-input");
        for (String directory : List.of("accounts", "profiles", "tls", "demoinfo")) {
            Files.createDirectories(input.resolve(directory));
        }
        for (String template : TEMPLATES) {
            copyIfMissing(
                    config.resolve("split").resolve(template),
                    input.resolve("examples").resolve(template));
        }
        // A selectable OT&E profile and its matching TLS settings work without manual copying.
        // The account remains empty until imported or entered by the user; auto-login stays off.
        copyIfMissing(
                config.resolve("split/profiles/v1.example.properties"),
                input.resolve("profiles/testepp-v1.properties"));
        copyIfMissing(
                config.resolve("split/tls/ote.example.properties"),
                input.resolve("tls/testepp-v1.properties"));
        copyIfMissing(
                config.resolve("split/demoinfo/defaults.example.properties"),
                input.resolve("demoinfo/default.properties"));
        copyIfMissing(
                config.resolve("epp-client.example.properties"),
                input.resolve("epp-client.example.properties"));
        copyIfMissing(readme, image.resolve("README.md"));
    }

    private static void validateResources(Path config, Path readme) throws IOException {
        requireFile(readme);
        requireFile(config.resolve("epp-client.example.properties"));
        for (String template : TEMPLATES) requireFile(config.resolve("split").resolve(template));
    }

    private static void requireFile(Path path) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Missing packaging resource: " + path);
        }
    }

    /** Also permits repairing an existing image without overwriting the user's configuration. */
    private static void copyIfMissing(Path source, Path target) throws IOException {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            requireFile(target);
            return;
        }
        Files.createDirectories(target.getParent());
        Files.copy(source, target);
    }
}
