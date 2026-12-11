package kz.kaznic.eppclient;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.profile.ProfileRegistry;

/** Loads local connection settings without exposing credentials in diagnostics. */
public final class EppConfigFile {
    private final Path source;
    private final EppClientConfig client;
    private final Properties properties;

    private EppConfigFile(Path source, EppClientConfig client, Properties properties) {
        this.source = source;
        this.client = client;
        this.properties = properties;
    }

    /**
     * Loads a server profile with namespaced credentials from secrets.properties.
     *
     * @param source server profile
     * @return loaded configuration
     * @throws IOException if a file cannot be read
     * @throws IllegalArgumentException if a required key is missing or a value is invalid,
     *     including a server.profile that names no installed profile
     */
    public static EppConfigFile load(Path source) throws IOException {
        return load(source, ProfileRegistry.discover());
    }

    /**
     * Loads a server profile with namespaced credentials from secrets.properties, resolving {@code
     * server.profile} among the given profiles.
     *
     * @param source server profile
     * @param profiles installed profiles that server.profile may name
     * @return loaded configuration
     * @throws IOException if a file cannot be read
     * @throws IllegalArgumentException if a required key is missing or a value is invalid,
     *     including a server.profile that names no profile of the registry
     * @throws NullPointerException if an argument is null
     */
    public static EppConfigFile load(Path source, ProfileRegistry profiles) throws IOException {
        java.util.Objects.requireNonNull(profiles, "profiles");
        Path normalized = source.toAbsolutePath().normalize();
        Properties properties = read(normalized);
        for (String key : properties.stringPropertyNames()) {
            if (isSecret(key))
                throw new IllegalArgumentException(
                        "Profile credentials must be stored in secrets.properties");
        }
        Path secrets = secretsFile(normalized);
        if (Files.isRegularFile(secrets)) {
            Properties values = read(secrets);
            String prefix = secretPrefix(normalized);
            for (String key : values.stringPropertyNames()) {
                if (key.startsWith(prefix) && isSecret(key.substring(prefix.length())))
                    properties.setProperty(key.substring(prefix.length()), values.getProperty(key));
            }
        }
        return new EppConfigFile(
                normalized, parseClient(properties, normalized.getParent(), profiles), properties);
    }

    /**
     * Builds a configuration from settings that already include the credentials, for example a
     * single-file desktop profile that keeps login and password next to the server settings.
     *
     * <p>{@link #load(Path)} requires separate credential storage; this factory supports a single
     * configuration file per account.
     *
     * @param source file the settings came from; relative TLS store paths resolve against its
     *     directory
     * @param properties server.*, tls.* and credentials.* settings
     * @return validated configuration
     * @throws IllegalArgumentException if a required key is missing or a value is invalid,
     *     including a server.profile that names no installed profile
     */
    public static EppConfigFile of(Path source, Properties properties) {
        return of(source, properties, ProfileRegistry.discover());
    }

    /**
     * Builds a configuration from settings that already include the credentials, resolving {@code
     * server.profile} among the given profiles; see {@link #of(Path, Properties)}.
     *
     * @param source file the settings came from; relative TLS store paths resolve against its
     *     directory
     * @param properties server.*, tls.* and credentials.* settings
     * @param profiles installed profiles that server.profile may name
     * @return validated configuration
     * @throws IllegalArgumentException if a required key is missing or a value is invalid,
     *     including a server.profile that names no profile of the registry
     * @throws NullPointerException if an argument is null
     */
    public static EppConfigFile of(Path source, Properties properties, ProfileRegistry profiles) {
        java.util.Objects.requireNonNull(profiles, "profiles");
        Path normalized = source.toAbsolutePath().normalize();
        Properties copy = new Properties();
        copy.putAll(properties);
        return new EppConfigFile(
                normalized, parseClient(copy, normalized.getParent(), profiles), copy);
    }

    /**
     * Parses connection settings already held in memory, for example a browser-uploaded properties
     * file. The input is not modified or written to disk. Relative key/trust store paths resolve
     * against {@code tlsBase}; credentials and store passwords must be kept out of diagnostics.
     *
     * <p>{@code server.profile} is resolved among the profiles installed on the classpath, see
     * {@link ProfileRegistry#discover()}.
     *
     * @param properties combined server.*, credentials.* and optional tls.* settings
     * @param tlsBase directory used to resolve relative TLS store paths
     * @return validated client configuration
     * @throws IllegalArgumentException if a required key is missing, a value is invalid,
     *     server.profile names no installed profile, or no profile is installed
     * @throws NullPointerException if properties or tlsBase is null
     */
    public static EppClientConfig parseClient(Properties properties, Path tlsBase) {
        java.util.Objects.requireNonNull(properties, "properties");
        java.util.Objects.requireNonNull(tlsBase, "tlsBase");
        return parseClient(properties, tlsBase, ProfileRegistry.discover());
    }

    /**
     * Parses connection settings already held in memory, resolving {@code server.profile} (a
     * profile version such as v1) among the given profiles.
     *
     * @param properties combined server.*, credentials.* and optional tls.* settings
     * @param tlsBase directory used to resolve relative TLS store paths
     * @param profiles installed profiles that server.profile may name
     * @return validated client configuration
     * @throws IllegalArgumentException if a required key is missing, a value is invalid, or
     *     server.profile is missing, "auto" or names no profile of the registry
     * @throws NullPointerException if an argument is null
     */
    public static EppClientConfig parseClient(
            Properties properties, Path tlsBase, ProfileRegistry profiles) {
        java.util.Objects.requireNonNull(properties, "properties");
        java.util.Objects.requireNonNull(tlsBase, "tlsBase");
        java.util.Objects.requireNonNull(profiles, "profiles");
        EppClientConfig.TlsConfig tls =
                new EppClientConfig.TlsConfig(
                        path(tlsBase, properties.getProperty("tls.keyStore")),
                        properties.getProperty("tls.keyStorePassword", ""),
                        properties.getProperty("tls.keyStoreType", "PKCS12"),
                        path(tlsBase, properties.getProperty("tls.trustStore")),
                        properties.getProperty("tls.trustStorePassword", ""),
                        properties.getProperty("tls.trustStoreType", "PKCS12"),
                        bool(properties, "tls.verifyHostname", true));
        return EppClientConfig.builder()
                .host(required(properties, "server.host"))
                .port(integer(properties, "server.port", EppClientConfig.DEFAULT_PORT))
                .tls(bool(properties, "server.tls", true))
                .allowPlaintextForOte(bool(properties, "server.allowPlaintextForOte", false))
                .connectTimeout(
                        Duration.ofMillis(
                                integer(properties, "server.connectTimeoutMillis", 10_000)))
                .readTimeout(
                        Duration.ofMillis(integer(properties, "server.readTimeoutMillis", 30_000)))
                .credentials(
                        properties.getProperty("credentials.login", ""),
                        properties.getProperty("credentials.password", ""))
                .profile(profile(properties.getProperty("server.profile"), profiles))
                .tlsConfig(tls)
                .build();
    }

    /** server.profile: a profile version such as v1; it must be set, "auto" is refused. */
    private static Profile profile(String value, ProfileRegistry profiles) {
        if (value == null || value.isBlank() || "auto".equalsIgnoreCase(value.trim())) {
            throw new IllegalArgumentException(
                    "server.profile is required: use a profile version such as v1");
        }
        return profiles.find(value)
                .orElseThrow(
                        () ->
                                new IllegalArgumentException(
                                        "Unknown EPP profile "
                                                + value.trim()
                                                + "; installed profiles: "
                                                + installed(profiles)));
    }

    private static String installed(ProfileRegistry profiles) {
        return profiles.profiles().stream().map(Profile::version).sorted().toList().toString();
    }

    /**
     * Reads a UTF-8 properties file.
     *
     * @param file properties file
     * @return loaded properties
     * @throws IOException if the file cannot be read
     */
    public static Properties read(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    /**
     * Returns the server profile identifying the connection; passwords are saved in
     * secrets.properties.
     *
     * @return normalized absolute path
     */
    public Path source() {
        return source;
    }

    /**
     * Returns the connection settings built from the loaded properties.
     *
     * @return client configuration
     */
    public EppClientConfig client() {
        return client;
    }

    /**
     * Returns a defensive copy of the loaded connection settings.
     *
     * @return copy of the merged properties, including credentials; unsuitable for diagnostic logs
     */
    public Properties properties() {
        Properties copy = new Properties();
        copy.putAll(properties);
        return copy;
    }

    /**
     * Describes the source file for diagnostics; credentials are never included.
     *
     * @return text with the source path and a masked credentials marker
     */
    @Override
    public String toString() {
        return "EppConfigFile[source=" + source + ", credentials=<sensitive>]";
    }

    /**
     * Identifies credentials and other sensitive settings.
     *
     * @param key setting name
     * @return true for credentials and other secret values
     */
    public static boolean isSecret(String key) {
        String lower = key.toLowerCase(java.util.Locale.ROOT);
        return lower.startsWith("credentials.")
                || lower.contains("password")
                || lower.contains("secret")
                || lower.endsWith("token")
                || lower.endsWith("apikey")
                || lower.endsWith("authinfo");
    }

    /**
     * Resolves the installation's secrets file from a server profile path.
     *
     * @param profile server profile
     * @return normalized absolute path to secrets.properties
     */
    public static Path secretsFile(Path profile) {
        Path parent = profile.toAbsolutePath().normalize().getParent();
        return (parent.getFileName().toString().equals("profiles") ? parent.getParent() : parent)
                .resolve("secrets.properties");
    }

    /**
     * Derives the secret-key namespace from the server profile filename.
     *
     * @param profile server profile
     * @return prefix in the form {@code profile.<profile-name>.}
     */
    public static String secretPrefix(Path profile) {
        return "profile."
                + profile.getFileName().toString().replaceFirst("(?i)\\.properties$", "")
                + ".";
    }

    /**
     * Updates one profile's secrets while preserving other profiles' saved values.
     *
     * @param profile server profile
     * @param updates secret values for this profile
     * @throws IOException if the secrets file cannot be saved
     */
    public static synchronized void updateSecrets(Path profile, Properties updates)
            throws IOException {
        Path file = secretsFile(profile);
        Properties values = Files.isRegularFile(file) ? read(file) : new Properties();
        String prefix = secretPrefix(profile);
        for (String key : updates.stringPropertyNames()) {
            if (!isSecret(key)) throw new IllegalArgumentException("Not a secret setting: " + key);
            values.setProperty(prefix + key, updates.getProperty(key));
        }
        write(file, values);
    }

    /**
     * Saves local settings as UTF-8 properties through a temporary file. Replacement is atomic when
     * supported by the filesystem; otherwise, a regular replacement move is used. The settings
     * usually hold credentials, so the file is limited to its owner where the filesystem allows:
     * {@code rw-------} on POSIX, an ACL with only the owner and the current user on Windows. If
     * the permissions cannot be set, the file keeps those inherited from its folder.
     *
     * @param file destination file
     * @param values settings to persist
     * @throws IOException if writing, replacement or temporary-file cleanup fails
     */
    public static void write(Path file, Properties values) throws IOException {
        Path directory = file.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".settings-", ".tmp");
        try {
            // Restricted before any secret is written to it.
            restrictToOwner(temporary);
            try (java.io.Writer writer =
                    Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                values.store(writer, "EPP Client local settings");
            }
            try {
                Files.move(
                        temporary,
                        file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        // The replaced file's own ACL is gone, and a non-atomic move need not keep the temporary
        // file's permissions: apply them to the destination again.
        restrictToOwner(file);
    }

    /**
     * Limits a file to its owner: {@code rw-------} on POSIX; on Windows an ACL that grants access
     * to the owner and the current user only. Best effort: on failure the file is left as it is.
     */
    private static void restrictToOwner(Path file) {
        try {
            PosixFileAttributeView posix =
                    Files.getFileAttributeView(file, PosixFileAttributeView.class);
            if (posix != null) {
                posix.setPermissions(PosixFilePermissions.fromString("rw-------"));
                return;
            }
            AclFileAttributeView acl = Files.getFileAttributeView(file, AclFileAttributeView.class);
            if (acl == null) return;
            // The current user matters when an elevated process makes Administrators the owner.
            UserPrincipal user =
                    FileSystems.getDefault()
                            .getUserPrincipalLookupService()
                            .lookupPrincipalByName(System.getProperty("user.name"));
            List<AclEntry> entries = new ArrayList<>();
            for (UserPrincipal principal : new LinkedHashSet<>(List.of(acl.getOwner(), user)))
                entries.add(
                        AclEntry.newBuilder()
                                .setType(AclEntryType.ALLOW)
                                .setPrincipal(principal)
                                .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                                .build());
            acl.setAcl(entries);
        } catch (IOException | RuntimeException ignored) {
            // Permissions stay as inherited from the folder; the settings are still saved.
        }
    }

    /**
     * Saves a registry-accepted password only in secrets.properties.
     *
     * @param source active server profile
     * @param newPassword password accepted by the registry
     * @throws IOException if the secrets file cannot be read or updated
     * @throws IllegalArgumentException if the new password is null or empty
     * @throws IllegalStateException if the profile has no saved password
     */
    public static synchronized void replacePassword(Path source, String newPassword)
            throws IOException {
        if (newPassword == null || newPassword.isEmpty())
            throw new IllegalArgumentException("New password is required");
        Path file = secretsFile(source);
        Properties values = read(file);
        String key = secretPrefix(source) + "credentials.password";
        if (!values.containsKey(key))
            throw new IllegalStateException("Saved profile password is missing");
        values.setProperty(key, newPassword);
        write(file, values);
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key, "").trim();
        if (value.isBlank()) throw new IllegalArgumentException("Missing property " + key);
        return value;
    }

    private static int integer(Properties properties, String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) return defaultValue;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Property " + key + " must be an integer", exception);
        }
    }

    private static boolean bool(Properties properties, String key, boolean defaultValue) {
        String value = properties.getProperty(key);
        if (value == null) return defaultValue;
        if ("true".equalsIgnoreCase(value.trim())) return true;
        if ("false".equalsIgnoreCase(value.trim())) return false;
        throw new IllegalArgumentException("Property " + key + " must be true or false");
    }

    private static Path path(Path base, String value) {
        if (value == null || value.isBlank()) return null;
        Path path = Path.of(value.trim());
        return (path.isAbsolute() ? path : base.resolve(path)).normalize();
    }
}
