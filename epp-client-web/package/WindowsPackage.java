import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Builds a Windows app image from the assembled JAR using the current JDK. */
public final class WindowsPackage {
    private WindowsPackage() {}

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length != 6) {
            throw new IllegalArgumentException(
                    "Expected: build directory, output directory, JAR base name, version, "
                            + "debug launcher, private-input directory");
        }
        if (!System.getProperty("os.name").startsWith("Windows")) {
            throw new IllegalStateException("Build the Windows image on Windows with JDK 25.");
        }
        Path build = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        String jarName = args[2] + ".jar";
        Path jar = build.resolve(jarName);
        Path debugLauncher = Path.of(args[4]).toAbsolutePath().normalize();
        Path input = Path.of(args[5]).toAbsolutePath().normalize();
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
        validateResources(input);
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
            prepareImage(image, input);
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

    /** Copies the project's own private-input, so the image logs in with the same files. */
    static void prepareImage(Path image, Path input) throws IOException {
        validateResources(input);
        Path target = image.resolve("private-input");
        try (var paths = Files.walk(input)) {
            for (Path source :
                    paths.filter(Files::isRegularFile)
                            .filter(
                                    path ->
                                            !path.getFileName()
                                                    .toString()
                                                    .equals("object-history.properties"))
                            .filter(
                                    path ->
                                            !path.getFileName()
                                                    .toString()
                                                    .startsWith("object-history.sqlite"))
                            .filter(
                                    path ->
                                            !path.getFileName()
                                                    .toString()
                                                    .startsWith(".object-history-"))
                            .toList()) {
                copyIfMissing(source, target.resolve(input.relativize(source).toString()));
            }
        }
    }

    /** Without a server profile the packaged application could not offer a login. */
    private static void validateResources(Path input) throws IOException {
        Path profiles = input.resolve("profiles");
        if (!Files.isDirectory(profiles, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Missing packaging resource: " + profiles);
        }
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
