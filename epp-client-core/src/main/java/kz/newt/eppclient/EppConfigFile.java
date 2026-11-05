package kz.newt.eppclient;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kz.newt.eppclient.profile.ProfilePreference;

/** Loads the existing local properties format without exposing credentials in diagnostics. */
public final class EppConfigFile {
    private static final String PASSWORD_KEY = "credentials.password";
    private static final List<String> TLS_SERVER_KEYS =
            List.of("server.tls", "server.allowPlaintextForOte");
    private static final Pattern PASSWORD_LINE =
            Pattern.compile(
                    "([ \\t\\f]*credentials\\.password)([ \\t\\f]*[=:][ \\t\\f]*|[ \\t\\f]+|$)");

    private final Path source;
    private final EppClientConfig client;
    private final Properties properties;

    private EppConfigFile(Path source, EppClientConfig client, Properties properties) {
        this.source = source;
        this.client = client;
        this.properties = properties;
    }

    /**
     * Loads a combined properties file, or a manifest whose files.account, files.profile and
     * optional files.tls and files.demoinfo entries point to separate files.
     *
     * @param source properties file or manifest; relative manifest paths resolve against it
     * @return loaded configuration
     * @throws IOException if a file cannot be read
     * @throws IllegalArgumentException if a required key is missing or a value is invalid
     */
    public static EppConfigFile load(Path source) throws IOException {
        Path normalized = source.toAbsolutePath().normalize();
        Properties properties = read(normalized);
        if (properties.containsKey("files.account")) {
            return load(
                    component(normalized, properties, "account"),
                    component(normalized, properties, "profile"),
                    optionalComponent(normalized, properties, "tls"),
                    optionalComponent(normalized, properties, "demoinfo"));
        }
        return new EppConfigFile(
                normalized, client(properties, normalized.getParent()), properties);
    }

    /**
     * Combines an account file, a profile file and optional TLS and demoinfo files into one
     * configuration. Each file owns its keys, so a defaults file cannot replace account
     * credentials. TLS and demoinfo are optional; store paths are relative to the TLS file. The
     * account file is the source, so a password change rewrites only that file. Without an account
     * the credentials stay empty and the profile is the source.
     *
     * @param account file with credentials.* keys, or null
     * @param profile non-null file with server.* and rdap.* keys
     * @param tls file with tls.* keys and the TLS server switches, or null
     * @param demoinfo file with demo.* form defaults, or null
     * @return combined configuration
     * @throws IOException if a file cannot be read
     * @throws IllegalArgumentException if a required key is missing or a value is invalid
     */
    public static EppConfigFile load(Path account, Path profile, Path tls, Path demoinfo)
            throws IOException {
        Path profileFile = profile.toAbsolutePath().normalize();
        Path accountFile = account == null ? profileFile : account.toAbsolutePath().normalize();
        Properties combined = new Properties();
        if (account != null) merge(combined, read(accountFile), "credentials.");
        Properties server = read(profileFile);
        for (String key : server.stringPropertyNames()) {
            if ((key.startsWith("server.") && !TLS_SERVER_KEYS.contains(key))
                    || key.startsWith("rdap.")) combined.setProperty(key, server.getProperty(key));
        }
        Path tlsBase = accountFile.getParent();
        if (tls != null) {
            Path tlsFile = tls.toAbsolutePath().normalize();
            Properties security = read(tlsFile);
            merge(combined, security, "tls.");
            for (String key : TLS_SERVER_KEYS) {
                if (security.containsKey(key)) combined.setProperty(key, security.getProperty(key));
            }
            tlsBase = tlsFile.getParent();
        }
        if (demoinfo != null) merge(combined, read(demoinfo.toAbsolutePath().normalize()), "demo.");
        return new EppConfigFile(accountFile, client(combined, tlsBase), combined);
    }

    private static EppClientConfig client(Properties properties, Path tlsBase) {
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
     * Resolves a files.&lt;part&gt; entry of a manifest against the manifest directory.
     *
     * @param manifest manifest file
     * @param properties properties read from the manifest
     * @param part component name such as account or profile
     * @return normalized component path
     * @throws IllegalArgumentException if the entry is missing
     */
    public static Path component(Path manifest, Properties properties, String part) {
        return path(
                manifest.toAbsolutePath().normalize().getParent(),
                required(properties, "files." + part));
    }

    private static Path optionalComponent(Path manifest, Properties properties, String part) {
        return properties.getProperty("files." + part, "").isBlank()
                ? null
                : component(manifest, properties, part);
    }

    private static void merge(Properties target, Properties source, String prefix) {
        for (String key : source.stringPropertyNames()) {
            if (key.startsWith(prefix)) target.setProperty(key, source.getProperty(key));
        }
    }

    /**
     * Returns the file a password change rewrites: the account file, or the loaded file.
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
     * Returns a copy so callers cannot alter the loaded settings of this connection.
     *
     * @return copy of the merged properties, including credentials; keep it out of logs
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
     * Stores the new password after the registry accepted it. Only the value of the active
     * credentials.password entry changes; comments, other entries and line endings stay as they
     * are. The rewritten text must load back with the new password and otherwise identical
     * properties before it atomically replaces the file.
     *
     * @param source account file, or a manifest whose files.account entry is followed
     * @param newPassword nonempty password accepted by the registry
     * @throws IllegalArgumentException if newPassword is null or empty
     * @throws IllegalStateException if the file has no password entry or cannot be rewritten safely
     * @throws IOException if reading or replacing the file fails
     */
    public static void replacePassword(Path source, String newPassword) throws IOException {
        if (newPassword == null || newPassword.isEmpty())
            throw new IllegalArgumentException("New password is required");
        Path normalized = source.toAbsolutePath().normalize();
        Properties manifest = read(normalized);
        if (manifest.containsKey("files.account"))
            normalized = component(normalized, manifest, "account");
        String text = Files.readString(normalized, StandardCharsets.UTF_8);
        Properties expected = new Properties();
        expected.load(new StringReader(text));
        if (!expected.containsKey(PASSWORD_KEY))
            throw new IllegalStateException(PASSWORD_KEY + " is missing in " + normalized);
        expected.setProperty(PASSWORD_KEY, newPassword);

        String rewritten = withPassword(text, newPassword);
        Properties actual = new Properties();
        actual.load(new StringReader(rewritten));
        if (!expected.equals(actual))
            throw new IllegalStateException("Cannot rewrite " + PASSWORD_KEY + " safely");

        Path temporary = Files.createTempFile(normalized.getParent(), ".epp-config-", ".tmp");
        try {
            Files.writeString(temporary, rewritten, StandardCharsets.UTF_8);
            try {
                Files.move(
                        temporary,
                        normalized,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, normalized, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Replaces the value of the last active credentials.password line, as Properties reads it. */
    private static String withPassword(String text, String newPassword) {
        List<int[]> lines = new ArrayList<>();
        for (int start = 0; start < text.length(); ) {
            int end = start;
            while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r')
                end++;
            int next = end;
            if (next < text.length() && text.charAt(next) == '\r') next++;
            if (next < text.length() && text.charAt(next) == '\n') next++;
            lines.add(new int[] {start, end});
            start = next;
        }
        int target = -1;
        boolean continuation = false;
        boolean targetContinues = false;
        for (int index = 0; index < lines.size(); index++) {
            String line = text.substring(lines.get(index)[0], lines.get(index)[1]);
            String content = line.stripLeading();
            boolean comment = !continuation && (content.startsWith("#") || content.startsWith("!"));
            boolean continues = !comment && endsWithOddBackslashes(line);
            if (!continuation && !comment && PASSWORD_LINE.matcher(line).lookingAt()) {
                target = index;
                targetContinues = continues;
            }
            continuation = continues;
        }
        if (target < 0) throw new IllegalStateException(PASSWORD_KEY + " line not found");
        if (targetContinues)
            throw new IllegalStateException(
                    PASSWORD_KEY + " spans several lines; update it manually");
        int[] bounds = lines.get(target);
        Matcher matcher = PASSWORD_LINE.matcher(text.substring(bounds[0], bounds[1]));
        matcher.lookingAt();
        String separator = matcher.group(2).isEmpty() ? "=" : matcher.group(2);
        return text.substring(0, bounds[0])
                + matcher.group(1)
                + separator
                + escapeValue(newPassword)
                + text.substring(bounds[1]);
    }

    private static boolean endsWithOddBackslashes(String line) {
        int count = 0;
        for (int index = line.length() - 1; index >= 0 && line.charAt(index) == '\\'; index--)
            count++;
        return count % 2 == 1;
    }

    /** Properties value escaping: keeps leading spaces, backslashes and non-ASCII intact. */
    private static String escapeValue(String value) {
        StringBuilder escaped = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char c = value.charAt(index);
            switch (c) {
                case '\\' -> escaped.append("\\\\");
                case '\t' -> escaped.append("\\t");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\f' -> escaped.append("\\f");
                case ' ' -> escaped.append(index == 0 ? "\\ " : " ");
                case '#', '!', '=', ':' -> escaped.append('\\').append(c);
                default -> {
                    if (c < 0x20 || c > 0x7e) escaped.append(String.format("\\u%04X", (int) c));
                    else escaped.append(c);
                }
            }
        }
        return escaped.toString();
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
