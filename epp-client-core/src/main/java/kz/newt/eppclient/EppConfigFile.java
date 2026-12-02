package kz.newt.eppclient;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Properties;
import kz.newt.eppclient.profile.ProfilePreference;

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
     * @throws IllegalArgumentException if a required key is missing or a value is invalid
     */
    public static EppConfigFile load(Path source) throws IOException {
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
                normalized, parseClient(properties, normalized.getParent()), properties);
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
     * @throws IllegalArgumentException if a required key is missing or a value is invalid
     */
    public static EppConfigFile of(Path source, Properties properties) {
        Path normalized = source.toAbsolutePath().normalize();
        Properties copy = new Properties();
        copy.putAll(properties);
        return new EppConfigFile(normalized, parseClient(copy, normalized.getParent()), copy);
    }

    /**
     * Parses connection settings already held in memory, for example a browser-uploaded properties
     * file. The input is not modified or written to disk. Relative key/trust store paths resolve
     * against {@code tlsBase}; credentials and store passwords must be kept out of diagnostics.
     *
     * @param properties combined server.*, credentials.* and optional tls.* settings
     * @param tlsBase directory used to resolve relative TLS store paths
     * @return validated client configuration
     * @throws IllegalArgumentException if a required key is missing or a value is invalid
     * @throws NullPointerException if properties or tlsBase is null
     */
    public static EppClientConfig parseClient(Properties properties, Path tlsBase) {
        java.util.Objects.requireNonNull(properties, "properties");
        java.util.Objects.requireNonNull(tlsBase, "tlsBase");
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
                .port(integer(properties, "server.port", 700))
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
                .profile(ProfilePreference.parse(properties.getProperty("server.profile")))
                .tlsConfig(tls)
                .build();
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
     * supported by the filesystem; otherwise, a regular replacement move is used.
     *
     * @param file destination file
     * @param values settings to persist
     * @throws IOException if writing, replacement or temporary-file cleanup fails
     */
    public static void write(Path file, Properties values) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temporary =
                Files.createTempFile(file.toAbsolutePath().getParent(), ".settings-", ".tmp");
        try {
            try (java.io.Writer writer =
                    Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                values.store(writer, "EPP client local settings");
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
