import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.lang.module.ResolvedModule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Builds a Windows app image from the assembled JAR using the current JDK, then the release archive
 * {@code EPP-Client.zip} (with a {@code .sha256} file) next to the image.
 */
public final class WindowsPackage {
    private static final String NAME = "EPP-Client";

    private WindowsPackage() {}

    public static void main(String[] args)
            throws IOException, InterruptedException, NoSuchAlgorithmException {
        if (args.length != 8) {
            throw new IllegalArgumentException(
                    "Expected: build directory, output directory, JAR base name, version, "
                            + "debug launcher, settings template, minimum JDK, excluded modules");
        }
        if (!System.getProperty("os.name").startsWith("Windows")) {
            throw new IllegalStateException("Build the Windows image on Windows with JDK 25.");
        }
        // jpackage copies the JDK running this build into the image: a JDK without the latest
        // security patches would ship to every registrar with the exe.
        Runtime.Version minimum = Runtime.Version.parse(args[6].trim());
        Runtime.Version current = Runtime.version();
        if (current.compareToIgnoreOptional(minimum) < 0) {
            throw new IllegalStateException(
                    "The build JDK "
                            + current
                            + " is older than the required "
                            + minimum
                            + ". Install the latest JDK 25 update or set -Dwindows.minJdk=<version>"
                            + " deliberately.");
        }
        Path build = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        String jarName = args[2] + ".jar";
        Path jar = build.resolve(jarName);
        Path debugLauncher = Path.of(args[4]).toAbsolutePath().normalize();
        Path settingsTemplate = Path.of(args[5]).toAbsolutePath().normalize();
        Path jpackage = Path.of(System.getProperty("java.home"), "bin", "jpackage.exe");
        if (!Files.isRegularFile(jar)
                || !Files.isRegularFile(jpackage)
                || !Files.isRegularFile(debugLauncher)
                || !Files.isDirectory(settingsTemplate)) {
            throw new IOException(
                    "The application JAR, jpackage, debug launcher or settings template is"
                            + " missing.");
        }
        Set<String> excluded =
                Arrays.stream(args[7].split(","))
                        .map(String::trim)
                        .filter(name -> !name.isEmpty())
                        .collect(Collectors.toCollection(TreeSet::new));
        String modules = String.join(",", runtimeModules(excluded));

        Path image = output.resolve(NAME);
        removePreviousImage(image, settingsTemplate);
        Files.createDirectories(output);
        Path archive = output.resolve(NAME + ".zip");
        Path checksum = output.resolve(NAME + ".zip.sha256");
        Files.deleteIfExists(archive);
        Files.deleteIfExists(checksum);
        Path staging = Files.createTempDirectory(build, "jpackage-");
        try {
            Files.copy(jar, staging.resolve(jarName));
            List<String> command =
                    List.of(
                            jpackage.toString(),
                            "--type",
                            "app-image",
                            "--name",
                            NAME,
                            "--app-version",
                            args[3],
                            "--input",
                            staging.toString(),
                            "--main-jar",
                            jarName,
                            "--dest",
                            output.toString(),
                            // Only the modules the application can use; no debugger agent,
                            // compiler or JShell in the shipped runtime.
                            "--add-modules",
                            modules,
                            "--jlink-options",
                            "--strip-debug --strip-native-commands --no-man-pages"
                                    + " --no-header-files",
                            "--java-options",
                            "-Depp.packageRoot=$ROOTDIR",
                            "--java-options",
                            "--enable-native-access=ALL-UNNAMED",
                            "--add-launcher",
                            NAME + "-Debug=" + debugLauncher);
            int exit = new ProcessBuilder(command).inheritIO().start().waitFor();
            if (exit != 0) throw new IOException("jpackage exited with code " + exit);

            // jpackage marks its output read-only; Maven must still be able to clean target.
            clearReadOnly(image);
            // The exe reads its settings from private-input next to it (-Depp.packageRoot);
            // an editable example profile ships there instead of an empty login screen.
            Path settings = image.resolve("private-input");
            try (var paths = Files.walk(settingsTemplate)) {
                for (Path source : paths.toList()) {
                    Path target = settings.resolve(settingsTemplate.relativize(source).toString());
                    if (Files.isDirectory(source)) Files.createDirectories(target);
                    else Files.copy(source, target);
                }
            }
            // Archived right away, before anyone runs the exe from here and creates
            // private-input/accounts.sqlite with real logins inside the image.
            String digest = zip(image, archive);
            Files.writeString(checksum, digest + " *" + archive.getFileName() + "\n");
            System.out.println("Embedded runtime: Java " + current);
            System.out.println("Runtime modules: " + modules);
            System.out.println("Settings template: " + settings);
            System.out.println("Ready: " + image.resolve(NAME + ".exe"));
            System.out.println("Archive: " + archive + " (SHA-256 " + digest + ")");
        } finally {
            // Cleanup is limited to the temporary input directory created by this invocation.
            if (!staging.getParent().equals(build)) {
                throw new IOException(
                        "Temporary packaging directory is outside the build directory.");
            }
            deleteTree(staging);
        }
    }

    /**
     * Modules of the embedded runtime, resolved as jpackage does for a non-modular JAR: the default
     * roots of JEP 261 with their service providers bound (locale data, charsets, the Windows key
     * store), but over the system modules without the excluded ones and without any module that
     * needs one of them. The full set is passed to jlink, which then binds nothing.
     */
    private static List<String> runtimeModules(Set<String> excluded) {
        ModuleFinder jdk = ModuleFinder.ofSystem();
        Map<String, ModuleDescriptor> system = new TreeMap<>();
        for (ModuleReference module : jdk.findAll()) {
            system.put(module.descriptor().name(), module.descriptor());
        }
        List<String> unknown = excluded.stream().filter(name -> !system.containsKey(name)).toList();
        if (!unknown.isEmpty()) {
            System.out.println("Not in this JDK, nothing to exclude: " + unknown);
        }
        Set<String> allowed =
                system.values().stream()
                        .filter(module -> !excluded.contains(module.name()))
                        .filter(module -> !requiresAny(module, excluded, system))
                        .map(ModuleDescriptor::name)
                        .collect(Collectors.toCollection(TreeSet::new));
        ModuleFinder permitted =
                new ModuleFinder() {
                    @Override
                    public Optional<ModuleReference> find(String name) {
                        return allowed.contains(name) ? jdk.find(name) : Optional.empty();
                    }

                    @Override
                    public Set<ModuleReference> findAll() {
                        return jdk.findAll().stream()
                                .filter(module -> allowed.contains(module.descriptor().name()))
                                .collect(Collectors.toSet());
                    }
                };
        Set<String> roots =
                system.values().stream()
                        .filter(WindowsPackage::defaultRoot)
                        .map(ModuleDescriptor::name)
                        .filter(allowed::contains)
                        .collect(Collectors.toSet());
        if (!roots.contains("java.se")) {
            throw new IllegalStateException(
                    "java.se would be left out of the runtime; check -Dwindows.excludeModules.");
        }
        List<String> modules =
                Configuration.empty()
                        .resolveAndBind(permitted, ModuleFinder.of(), roots)
                        .modules()
                        .stream()
                        .map(ResolvedModule::name)
                        .sorted()
                        .toList();
        List<String> left =
                system.keySet().stream().filter(name -> !modules.contains(name)).toList();
        System.out.println("Left out of the runtime: " + left);
        return modules;
    }

    /** java.se (it exports nothing itself) or a non-java.* module with an unqualified export. */
    private static boolean defaultRoot(ModuleDescriptor module) {
        if (module.name().equals("java.se")) return true;
        return !module.name().startsWith("java.")
                && module.exports().stream().anyMatch(export -> !export.isQualified());
    }

    /** Whether the module needs an excluded module at run time, directly or transitively. */
    private static boolean requiresAny(
            ModuleDescriptor root, Set<String> excluded, Map<String, ModuleDescriptor> system) {
        Set<String> seen = new TreeSet<>();
        ArrayDeque<ModuleDescriptor> pending = new ArrayDeque<>(List.of(root));
        while (!pending.isEmpty()) {
            for (ModuleDescriptor.Requires requires : pending.pop().requires()) {
                // "requires static" is compile-time only; jlink does not resolve it.
                if (requires.modifiers().contains(ModuleDescriptor.Requires.Modifier.STATIC))
                    continue;
                String name = requires.name();
                if (excluded.contains(name)) return true;
                ModuleDescriptor next = system.get(name);
                if (next != null && seen.add(name)) pending.push(next);
            }
        }
        return false;
    }

    /**
     * Makes room for a new image. An image that was never started is deleted; one whose
     * private-input holds more than the shipped template (accounts, history) was run from here and
     * is renamed instead, so that local logins are not lost.
     */
    private static void removePreviousImage(Path image, Path settingsTemplate) throws IOException {
        if (!Files.exists(image)) return;
        if (!Files.isRegularFile(image.resolve(NAME + ".exe"))
                || !Files.isDirectory(image.resolve("runtime"))) {
            throw new IOException(
                    image
                            + " exists but is not a "
                            + NAME
                            + " image. Move it elsewhere or choose"
                            + " -Dwindows.package.directory=<directory>.");
        }
        clearReadOnly(image);
        if (hasLocalData(image.resolve("private-input"), settingsTemplate)) {
            Path kept =
                    image.resolveSibling(
                            NAME
                                    + "-"
                                    + LocalDateTime.now()
                                            .format(
                                                    DateTimeFormatter.ofPattern(
                                                            "yyyyMMdd-HHmmss")));
            Files.move(image, kept);
            System.out.println(
                    "WARNING: the previous image holds local settings and was kept as " + kept);
        } else {
            deleteTree(image);
            System.out.println("Previous image removed: " + image);
        }
    }

    /** Whether a settings folder has anything besides the shipped profiles/testepp template. */
    private static boolean hasLocalData(Path settings, Path template) throws IOException {
        if (!Files.isDirectory(settings)) return false;
        try (var paths = Files.walk(settings)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                Path relative = settings.relativize(path);
                if (!relative.toString().replace('\\', '/').equals("profiles/testepp.properties"))
                    return true;
                Path original = template.resolve(relative);
                if (!Files.isRegularFile(original) || Files.mismatch(path, original) != -1)
                    return true;
            }
            return false;
        }
    }

    /** Writes the image as {@code EPP-Client/...} entries and returns the archive's SHA-256. */
    private static String zip(Path image, Path archive)
            throws IOException, NoSuchAlgorithmException {
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        Path base = image.getParent();
        try (OutputStream file = Files.newOutputStream(archive);
                DigestOutputStream digest = new DigestOutputStream(file, sha256);
                ZipOutputStream zip = new ZipOutputStream(digest);
                var paths = Files.walk(image)) {
            for (Path path : paths.sorted().toList()) {
                String name = base.relativize(path).toString().replace('\\', '/');
                if (Files.isDirectory(path)) {
                    zip.putNextEntry(new ZipEntry(name + "/"));
                } else {
                    zip.putNextEntry(new ZipEntry(name));
                    try (InputStream input = Files.newInputStream(path)) {
                        input.transferTo(zip);
                    }
                }
                zip.closeEntry();
            }
        }
        return HexFormat.of().formatHex(sha256.digest());
    }

    private static void clearReadOnly(Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                Files.setAttribute(path, "dos:readonly", false);
            }
        }
    }

    private static void deleteTree(Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
