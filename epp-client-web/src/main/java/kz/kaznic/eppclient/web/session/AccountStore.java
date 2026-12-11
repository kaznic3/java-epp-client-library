package kz.kaznic.eppclient.web.session;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import kz.kaznic.eppclient.EppConfigFile;
import org.sqlite.SQLiteConfig;

/**
 * Saved EPP accounts in {@code accounts.sqlite}: one row per login with its server, TLS and
 * credential settings as name/value pairs, plus the login-screen preferences. Relative TLS store
 * paths resolve against the settings directory.
 *
 * <p>The EPP password and the key/trust store passwords are stored encrypted with Windows DPAPI
 * ({@code dpapi:} prefix), readable only by the same Windows user. Values saved before encryption
 * are read as they are and encrypted on startup; where DPAPI is unavailable they stay plaintext.
 *
 * <p>Alternative profile layouts ({@code profiles/<login>.properties}, {@code profileN.properties}
 * with {@code secrets.properties}, {@code login.properties}) are imported by {@link #importFiles()}
 * and moved to {@code old/} with their passwords blanked. A {@code .properties} file without
 * credentials stays in {@code profiles/} as a server template for new accounts.
 */
public final class AccountStore {
    public static final String DATABASE = "accounts.sqlite";
    private static final String PROFILES = "profiles";
    private static final String BACKUP = "old";

    /** Setting that holds the display name of an account (optional). */
    public static final String NAME = "account.name";

    private static final String LOGIN = "credentials.login";
    private static final String PASSWORD = "credentials.password";
    private static final int SCHEMA = 2;

    /** Settings stored encrypted. */
    private static final Set<String> SECRETS =
            Set.of(PASSWORD, "tls.keyStorePassword", "tls.trustStorePassword");

    /** Prefix of a DPAPI-encrypted value (Base64 after the prefix). */
    private static final String PROTECTED = "dpapi:";

    /** Prefix of a plaintext value that would otherwise look encrypted. */
    private static final String PLAIN = "plain:";

    public record Preferences(String account) {}

    /** Port offered for a new account in the desktop application. */
    public static final int DEFAULT_PORT = 3121;

    /** Account setting: minutes between automatic poll rounds; absent or 0 means off. */
    static final String POLL_MINUTES = "session.pollMinutes";

    /** Account setting: a balance below this raw {@code account:balance} value is a warning. */
    static final String BALANCE_THRESHOLD = "session.balanceThreshold";

    /**
     * Background work for the session of one account, stored with its settings.
     *
     * @param pollMinutes minutes between automatic poll rounds, 0 when off
     * @param balanceThreshold balance below which the header warns; null when off
     */
    public record SessionSettings(int pollMinutes, java.math.BigDecimal balanceThreshold) {
        public static final SessionSettings OFF = new SessionSettings(0, null);

        /** Interval offered when automatic poll is switched on. */
        public static final int DEFAULT_POLL_MINUTES = 15;

        public static final int MIN_POLL_MINUTES = 5;
        public static final int MAX_POLL_MINUTES = 1440;

        public SessionSettings {
            if (pollMinutes != 0
                    && (pollMinutes < MIN_POLL_MINUTES || pollMinutes > MAX_POLL_MINUTES))
                throw new IllegalArgumentException(
                        "Интервал poll: от "
                                + MIN_POLL_MINUTES
                                + " до "
                                + MAX_POLL_MINUTES
                                + " минут");
        }

        public boolean polling() {
            return pollMinutes > 0;
        }

        /** Reads the settings of an account; malformed values count as switched off. */
        public static SessionSettings of(Properties values) {
            if (values == null) return OFF;
            int minutes = 0;
            try {
                minutes = Integer.parseInt(values.getProperty(POLL_MINUTES, "0").trim());
            } catch (NumberFormatException ignored) {
                // Treated as off.
            }
            if (minutes < MIN_POLL_MINUTES || minutes > MAX_POLL_MINUTES) minutes = 0;
            java.math.BigDecimal threshold = null;
            String text = values.getProperty(BALANCE_THRESHOLD, "").trim();
            try {
                if (!text.isEmpty()) threshold = new java.math.BigDecimal(text);
            } catch (NumberFormatException ignored) {
                // Treated as off.
            }
            return new SessionSettings(minutes, threshold);
        }
    }

    private final Path root;
    private final Path database;
    private boolean initialized;

    public AccountStore(Path root) {
        this.root = root.toAbsolutePath().normalize();
        database = this.root.resolve(DATABASE);
        try {
            importFiles();
        } catch (IOException | RuntimeException ignored) {
            // The files stay where they are; the import is retried by the refresh action.
        }
    }

    /** The settings directory ({@code private-input}). */
    public Path directory() {
        return root;
    }

    public Path database() {
        return database;
    }

    /** Saved logins in alphabetical order. */
    public List<String> accounts() throws IOException {
        return transaction(
                connection -> {
                    List<String> logins = new ArrayList<>();
                    try (Statement sql = connection.createStatement();
                            ResultSet rows =
                                    sql.executeQuery(
                                            "SELECT login FROM accounts ORDER BY login COLLATE"
                                                    + " NOCASE")) {
                        while (rows.next()) logins.add(rows.getString(1));
                    }
                    return List.copyOf(logins);
                });
    }

    /** The login as saved (logins are compared case-insensitively), or null if it is not saved. */
    public String find(String login) throws IOException {
        return transaction(connection -> stored(connection, login));
    }

    /** All settings of a saved account including its credentials, or null if it is not saved. */
    public Properties settings(String login) throws IOException {
        return transaction(connection -> read(connection, login));
    }

    public EppConfigFile load(String login) throws IOException {
        Properties values = settings(login);
        if (values == null)
            throw new IllegalArgumentException("Учётная запись не найдена: " + login);
        return EppConfigFile.of(database, values);
    }

    /**
     * Server settings for credentials typed on the login screen: the selected account, otherwise an
     * account or a template of the same server; null when nothing matches. The TLS settings of the
     * selected account are kept only for its own server (see {@link #forHost}).
     */
    public Properties baseFor(String selected, String host) throws IOException {
        if (selected != null) {
            Properties values = settings(selected);
            if (values != null) return forHost(values, host);
        }
        for (String login : accounts()) {
            Properties values = settings(login);
            if (values != null && sameHost(values, host)) return values;
        }
        for (Properties template : templates()) if (sameHost(template, host)) return template;
        return null;
    }

    /** Whether {@code base} describes the server {@code host} (host names ignore case). */
    public static boolean sameHost(Properties base, String host) {
        if (base == null || host == null || host.isBlank()) return false;
        return base.getProperty("server.host", "").trim().equalsIgnoreCase(host.trim());
    }

    /**
     * A copy of {@code base} for connecting to {@code host}. For another server the TLS settings
     * ({@code server.tls}, {@code server.allowPlaintextForOte}, {@code tls.*}) are not inherited:
     * plaintext allowed for a test server must never carry over to a production one, so the copy
     * has TLS on with the system stores.
     */
    public static Properties forHost(Properties base, String host) {
        Properties values = new Properties();
        values.putAll(base);
        if (sameHost(base, host)) return values;
        for (String name : base.stringPropertyNames())
            if (name.startsWith("tls.")) values.remove(name);
        tls(values, true);
        return values;
    }

    /** The first server template in {@code profiles/}, such as the shipped server.properties. */
    public Properties template() {
        List<Properties> templates = templates();
        return templates.isEmpty() ? null : templates.getFirst();
    }

    private List<Properties> templates() {
        Path directory = root.resolve(PROFILES);
        List<Properties> templates = new ArrayList<>();
        try {
            for (Path file : propertiesFiles(directory)) {
                Properties values = EppConfigFile.read(file);
                if (!hasCredentials(values))
                    templates.add(rebase(upgradeProfile(values), directory));
            }
        } catch (IOException | RuntimeException ignored) {
            // Unreadable templates only lose their prefill.
        }
        return templates;
    }

    /**
     * Settings of a new or changed account: {@code base} server settings plus the four fields. TLS
     * settings of {@code base} are kept only when it is for the same server (see {@link #forHost}).
     */
    public static Properties configure(
            Properties base, String login, String password, String host, int port) {
        Properties values = new Properties();
        if (base != null) values.putAll(forHost(base, host));
        else values.setProperty("server.profile", "v1");
        // The display name belongs to one account: it is kept only when the same login is updated.
        if (base == null || !login.trim().equalsIgnoreCase(base.getProperty(LOGIN, "").trim()))
            values.remove(NAME);
        values.remove("login.auto");
        values.setProperty("server.host", host.trim());
        values.setProperty("server.port", Integer.toString(port));
        values.setProperty(LOGIN, login.trim());
        values.setProperty(PASSWORD, password);
        return values;
    }

    /**
     * {@link #configure(Properties, String, String, String, int)} with a display name; blank for
     * none.
     */
    public static Properties configure(
            Properties base, String name, String login, String password, String host, int port) {
        Properties values = configure(base, login, password, host, port);
        if (name == null || name.isBlank()) values.remove(NAME);
        else values.setProperty(NAME, name.trim());
        return values;
    }

    /** Display names of the saved accounts by login; accounts without a name are left out. */
    public Map<String, String> names() throws IOException {
        return transaction(
                connection -> {
                    Map<String, String> names = new HashMap<>();
                    try (PreparedStatement sql =
                            connection.prepareStatement(
                                    "SELECT a.login, s.value FROM accounts a JOIN"
                                            + " account_settings s ON s.account_id ="
                                            + " a.account_id WHERE s.name = ?"); ) {
                        sql.setString(1, NAME);
                        try (ResultSet rows = sql.executeQuery()) {
                            while (rows.next())
                                if (rows.getString(2) != null && !rows.getString(2).isBlank())
                                    names.put(rows.getString(1), rows.getString(2));
                        }
                    }
                    return Map.copyOf(names);
                });
    }

    /** TLS on, or plaintext as the registry test server requires. */
    public static void tls(Properties values, boolean enabled) {
        values.setProperty("server.tls", Boolean.toString(enabled));
        values.setProperty("server.allowPlaintextForOte", Boolean.toString(!enabled));
    }

    public static boolean tls(Properties values) {
        return values == null || !"false".equalsIgnoreCase(values.getProperty("server.tls", ""));
    }

    /**
     * Adds the account named by {@code credentials.login} or replaces the settings of the saved
     * one. A saved account keeps its login as saved, even when typed in another case, so that the
     * object history of the registrar stays under one login.
     *
     * @return the saved login
     */
    public String save(Properties values) throws IOException {
        EppConfigFile.parseClient(values, root);
        String login = values.getProperty(LOGIN, "").trim();
        if (login.isEmpty() || values.getProperty(PASSWORD, "").isEmpty())
            throw new IllegalArgumentException("Требуются логин и пароль");
        return transaction(
                connection -> {
                    String saved = stored(connection, login);
                    String name = saved != null ? saved : login;
                    Properties copy = new Properties();
                    copy.putAll(values);
                    copy.setProperty(LOGIN, name);
                    return write(connection, name, copy);
                });
    }

    /** Removes the account and its settings; the remembered choice is forgotten with it. */
    public void delete(String login) throws IOException {
        transaction(
                connection -> {
                    String saved = stored(connection, login);
                    if (saved == null)
                        throw new IllegalArgumentException("Учётная запись не найдена: " + login);
                    long id = id(connection, saved);
                    update(connection, "DELETE FROM account_settings WHERE account_id = ?", id);
                    update(connection, "DELETE FROM accounts WHERE account_id = ?", id);
                    String remembered = preferenceValues(connection).get("account");
                    if (saved.equalsIgnoreCase(remembered))
                        update(connection, "DELETE FROM login_preferences");
                    return null;
                });
    }

    /** Persists a registry-accepted password of a saved account. */
    public void replacePassword(String login, String newPassword) throws IOException {
        if (newPassword == null || newPassword.isEmpty())
            throw new IllegalArgumentException("New password is required");
        transaction(
                connection -> {
                    Properties values = read(connection, login);
                    if (values == null)
                        throw new IllegalArgumentException("Учётная запись не найдена: " + login);
                    values.setProperty(PASSWORD, newPassword);
                    return write(connection, stored(connection, login), values);
                });
    }

    /** Automatic poll and balance warning of a saved account; off when it is not saved. */
    public SessionSettings sessionSettings(String login) throws IOException {
        return SessionSettings.of(settings(login));
    }

    /**
     * Replaces only the poll interval and the balance threshold of a saved account; its other
     * settings, credentials included, are not rewritten.
     */
    public void saveSessionSettings(String login, SessionSettings values) throws IOException {
        transaction(
                connection -> {
                    String saved = stored(connection, login);
                    if (saved == null)
                        throw new IllegalArgumentException("Учётная запись не найдена: " + login);
                    long id = id(connection, saved);
                    update(
                            connection,
                            "DELETE FROM account_settings WHERE account_id = ? AND name IN (?, ?)",
                            id,
                            POLL_MINUTES,
                            BALANCE_THRESHOLD);
                    String insert =
                            "INSERT INTO account_settings (account_id, name, value) VALUES (?, ?,"
                                    + " ?)";
                    if (values.polling())
                        update(
                                connection,
                                insert,
                                id,
                                POLL_MINUTES,
                                Integer.toString(values.pollMinutes()));
                    if (values.balanceThreshold() != null)
                        update(
                                connection,
                                insert,
                                id,
                                BALANCE_THRESHOLD,
                                values.balanceThreshold().toPlainString());
                    return null;
                });
    }

    /** The remembered account (or the first saved one) and whether to log in on startup. */
    public Preferences preferences() throws IOException {
        return transaction(
                connection -> {
                    Map<String, String> saved = preferenceValues(connection);
                    String account = stored(connection, saved.get("account"));
                    if (account == null) {
                        List<String> logins = new ArrayList<>();
                        try (Statement sql = connection.createStatement();
                                ResultSet rows =
                                        sql.executeQuery(
                                                "SELECT login FROM accounts ORDER BY login COLLATE"
                                                        + " NOCASE LIMIT 1")) {
                            if (rows.next()) logins.add(rows.getString(1));
                        }
                        return new Preferences(logins.isEmpty() ? null : logins.getFirst());
                    }
                    return new Preferences(account);
                });
    }

    public void savePreferences(String account) throws IOException {
        transaction(
                connection -> {
                    String saved = account == null ? null : stored(connection, account);
                    if (account != null && saved == null)
                        throw new IllegalArgumentException("Требуется сохранённая учётная запись");
                    update(connection, "DELETE FROM login_preferences");
                    if (saved != null) preference(connection, "account", saved);
                    return null;
                });
    }

    /**
     * Imports {@code profiles/*.properties} files that hold credentials (inline or in the shared
     * {@code secrets.properties}) and the choice remembered in {@code login.properties}. Imported
     * files move to {@code old/}; an account already in the database keeps its saved settings.
     *
     * @return number of accounts added
     */
    public synchronized int importFiles() throws IOException {
        Path directory = root.resolve(PROFILES);
        Path secretsFile = root.resolve("secrets.properties");
        Path preferencesFile = root.resolve("login.properties");
        Properties secrets =
                Files.isRegularFile(secretsFile)
                        ? EppConfigFile.read(secretsFile)
                        : new Properties();
        Map<String, String> imported = new HashMap<>();
        Set<String> importedSecrets = new LinkedHashSet<>();
        int added = 0;
        for (Path file : propertiesFiles(directory)) {
            Properties values = EppConfigFile.read(file);
            String sharedPrefix = null;
            if (!hasCredentials(values)) {
                String prefix = EppConfigFile.secretPrefix(file);
                for (String key : secrets.stringPropertyNames())
                    if (key.startsWith(prefix))
                        values.setProperty(
                                key.substring(prefix.length()), secrets.getProperty(key));
                if (!hasCredentials(values)) continue;
                sharedPrefix = prefix;
            }
            values.remove("login.auto");
            rebase(values, directory);
            String login = values.getProperty(LOGIN).trim();
            values.setProperty(LOGIN, login);
            boolean fresh =
                    transaction(
                            connection -> {
                                if (stored(connection, login) != null) return false;
                                write(connection, login, values);
                                return true;
                            });
            // A conflicting account must be reconciled before its source can be redacted.
            if (!fresh) continue;
            added++;
            if (sharedPrefix != null) {
                String prefix = sharedPrefix;
                secrets.stringPropertyNames().stream()
                        .filter(key -> key.startsWith(prefix))
                        .forEach(importedSecrets::add);
            }
            imported.put(relative(file), login);
            protectBackup(backup(file, PROFILES));
        }
        if (!importedSecrets.isEmpty()) {
            Properties remaining = new Properties();
            remaining.putAll(secrets);
            importedSecrets.forEach(remaining::remove);
            if (remaining.isEmpty()) protectBackup(backup(secretsFile, ""));
            else EppConfigFile.write(secretsFile, remaining);
        }
        if (Files.isRegularFile(preferencesFile)) {
            Properties remembered = EppConfigFile.read(preferencesFile);
            String login =
                    imported.get(remembered.getProperty("login.profile", "").replace('\\', '/'));
            boolean unset = transaction(connection -> preferenceValues(connection).isEmpty());
            if (login != null && unset) savePreferences(login);
            backup(preferencesFile, "");
        }
        return added;
    }

    /**
     * Reads a profile file given with {@code -Depp.config}: credentials in the file itself or,
     * alternatively, in the shared secrets.properties.
     */
    public static EppConfigFile loadFile(Path file) throws IOException {
        Properties values = EppConfigFile.read(file);
        if (hasCredentials(values)) return EppConfigFile.of(file, upgradeProfile(values));
        if (!legacyProfile(values)) return EppConfigFile.load(file);
        // As EppConfigFile.load, which would refuse the old profile name: add the secrets here.
        Path normalized = file.toAbsolutePath().normalize();
        Path secrets = EppConfigFile.secretsFile(normalized);
        if (Files.isRegularFile(secrets)) {
            Properties stored = EppConfigFile.read(secrets);
            String prefix = EppConfigFile.secretPrefix(normalized);
            for (String key : stored.stringPropertyNames()) {
                String name = key.substring(Math.min(prefix.length(), key.length()));
                if (key.startsWith(prefix) && EppConfigFile.isSecret(name))
                    values.setProperty(name, stored.getProperty(key));
            }
        }
        return EppConfigFile.of(normalized, upgradeProfile(values));
    }

    /**
     * Profile names written before the profile was called by its version alone: accounts saved by
     * earlier versions of this application hold {@code server.profile=kz:2026}.
     */
    private static final Set<String> LEGACY_PROFILES = Set.of("kz:2026", "kz:v1");

    /** Whether {@code values} name the .KZ profile by a name that is no longer accepted. */
    static boolean legacyProfile(Properties values) {
        String profile = values.getProperty("server.profile");
        return profile != null && LEGACY_PROFILES.contains(profile.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Replaces a {@linkplain #legacyProfile legacy} profile name with {@code v1}, the version of
     * the .KZ profile; other values are left alone.
     *
     * @return {@code values}, changed in place
     */
    static Properties upgradeProfile(Properties values) {
        if (legacyProfile(values)) values.setProperty("server.profile", "v1");
        return values;
    }

    /** The file holding the password of a {@code -Depp.config} profile. */
    public static Path passwordFile(Path profile) {
        try {
            return hasCredentials(EppConfigFile.read(profile))
                    ? profile
                    : EppConfigFile.secretsFile(profile);
        } catch (IOException | RuntimeException exception) {
            return profile;
        }
    }

    /** Persists a registry-accepted password in a {@code -Depp.config} profile file. */
    public static synchronized void replaceFilePassword(Path profile, String newPassword)
            throws IOException {
        Properties values = EppConfigFile.read(profile);
        if (!hasCredentials(values)) {
            EppConfigFile.replacePassword(profile, newPassword);
            return;
        }
        if (newPassword == null || newPassword.isEmpty())
            throw new IllegalArgumentException("New password is required");
        values.setProperty(PASSWORD, newPassword);
        EppConfigFile.write(profile, values);
    }

    private static boolean hasCredentials(Properties values) {
        return !values.getProperty(LOGIN, "").isBlank();
    }

    /** Makes relative TLS store paths of a file in {@code directory} relative to the root. */
    private Properties rebase(Properties values, Path directory) {
        for (String key : List.of("tls.keyStore", "tls.trustStore")) {
            String value = values.getProperty(key, "").trim();
            if (value.isEmpty() || Path.of(value).isAbsolute()) continue;
            values.setProperty(key, relative(directory.resolve(value)));
        }
        return values;
    }

    private static List<Path> propertiesFiles(Path directory) throws IOException {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return List.of();
        try (var files = Files.list(directory)) {
            return files.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(
                            p ->
                                    p.getFileName()
                                            .toString()
                                            .toLowerCase(Locale.ROOT)
                                            .endsWith(".properties"))
                    .sorted(
                            Comparator.comparing(
                                    p -> p.getFileName().toString(), String.CASE_INSENSITIVE_ORDER))
                    .toList();
        }
    }

    /**
     * Moves a file into old/<folder>/, never overwriting an earlier backup.
     *
     * @return the backup copy
     */
    private Path backup(Path file, String folder) throws IOException {
        Path directory = root.resolve(BACKUP).resolve(folder);
        String name = file.getFileName().toString();
        Path target = directory.resolve(name);
        for (int copy = 2; Files.exists(target); copy++)
            target = directory.resolve(name.replaceFirst("(\\.[^.]*)?$", "-" + copy + "$1"));
        Files.createDirectories(directory);
        Files.move(file, target);
        return target;
    }

    /**
     * Blanks the passwords in an imported file's backup (they are in the database now) and limits
     * it to the current user. Best effort: a backup that cannot be rewritten stays as it is.
     */
    private static void protectBackup(Path file) {
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            List<String> result = new ArrayList<>();
            result.add("# Пароли удалены после импорта в " + DATABASE);
            boolean changed = false;
            boolean continuation = false;
            for (String line : lines) {
                if (continuation) {
                    // The rest of a multi-line password value.
                    continuation = continues(line);
                    continue;
                }
                String key = propertyKey(line);
                if (key != null && key.toLowerCase(Locale.ROOT).endsWith("password")) {
                    String indent = line.substring(0, line.indexOf(key));
                    String rest = line.substring(indent.length() + key.length()).strip();
                    if (!rest.isEmpty() && !rest.equals("=") && !rest.equals(":")) changed = true;
                    result.add(indent + key + "=");
                    continuation = continues(line);
                } else {
                    result.add(line);
                }
            }
            if (changed) Files.write(file, result, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException ignored) {
            // Unreadable as UTF-8 or read-only: the backup keeps its contents.
        }
        restrictToUser(file);
    }

    /** The key of a properties line, or null for a blank or comment line. */
    private static String propertyKey(String line) {
        String text = line.stripLeading();
        if (text.isEmpty() || text.startsWith("#") || text.startsWith("!")) return null;
        int end = 0;
        while (end < text.length() && "=: \t\f".indexOf(text.charAt(end)) < 0) end++;
        return end == 0 ? null : text.substring(0, end);
    }

    /** Whether a properties line continues on the next line (odd number of trailing '\'). */
    private static boolean continues(String line) {
        int slashes = 0;
        for (int i = line.length() - 1; i >= 0 && line.charAt(i) == '\\'; i--) slashes++;
        return slashes % 2 == 1;
    }

    /**
     * Limits a settings file or directory to its user. On POSIX systems a file becomes {@code
     * rw-------} and a directory keeps its mode. On Windows the ACL grants access to the current
     * user and the owner only; the entries of a directory are inherited by the files created in it
     * later, such as SQLite journals, other databases and backups. Best effort: when the
     * permissions cannot be changed they stay as inherited and the caller carries on.
     *
     * @param path existing file or directory
     */
    static void restrictToUser(Path path) {
        try {
            boolean directory = Files.isDirectory(path);
            PosixFileAttributeView posix =
                    Files.getFileAttributeView(path, PosixFileAttributeView.class);
            if (posix != null) {
                if (!directory) posix.setPermissions(PosixFilePermissions.fromString("rw-------"));
                return;
            }
            AclFileAttributeView view =
                    Files.getFileAttributeView(path, AclFileAttributeView.class);
            if (view == null) return;
            UserPrincipal user =
                    FileSystems.getDefault()
                            .getUserPrincipalLookupService()
                            .lookupPrincipalByName(System.getProperty("user.name"));
            Set<AclEntryFlag> inherit =
                    directory
                            ? EnumSet.of(AclEntryFlag.FILE_INHERIT, AclEntryFlag.DIRECTORY_INHERIT)
                            : EnumSet.noneOf(AclEntryFlag.class);
            List<AclEntry> entries = new ArrayList<>();
            for (UserPrincipal principal : new LinkedHashSet<>(List.of(user, view.getOwner())))
                entries.add(
                        AclEntry.newBuilder()
                                .setType(AclEntryType.ALLOW)
                                .setPrincipal(principal)
                                .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                                .setFlags(inherit)
                                .build());
            view.setAcl(entries);
        } catch (IOException | RuntimeException ignored) {
            // Permissions stay as inherited from the folder.
        }
    }

    private String relative(Path file) {
        return root.relativize(file.toAbsolutePath().normalize()).toString().replace('\\', '/');
    }

    // ---------- SQL ----------

    @FunctionalInterface
    private interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    private synchronized <T> T transaction(Work<T> work) throws IOException {
        try {
            initialize();
            try (Connection connection = open()) {
                try {
                    T result = work.run(connection);
                    connection.commit();
                    return result;
                } catch (SQLException | RuntimeException exception) {
                    connection.rollback();
                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new IOException(DATABASE + ": " + exception.getMessage(), exception);
        }
    }

    private void initialize() throws IOException, SQLException {
        if (initialized) return;
        Files.createDirectories(root);
        // Files created here later (journals, other databases, backups) inherit the user-only ACL.
        restrictToUser(root);
        try (Connection connection = open();
                Statement sql = connection.createStatement()) {
            int version;
            try (ResultSet result = sql.executeQuery("PRAGMA user_version")) {
                result.next();
                version = result.getInt(1);
            }
            if (version > SCHEMA)
                throw new SQLException("Неподдерживаемая версия схемы " + version);
            if (version == 0) {
                sql.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS accounts (account_id INTEGER PRIMARY KEY,"
                                + " login TEXT NOT NULL UNIQUE COLLATE NOCASE, updated_at INTEGER"
                                + " NOT NULL)");
                sql.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS account_settings (account_id INTEGER NOT NULL"
                                + " REFERENCES accounts(account_id) ON DELETE CASCADE, name TEXT"
                                + " NOT NULL, value TEXT NOT NULL, PRIMARY KEY (account_id,"
                                + " name))");
                sql.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS login_preferences (name TEXT PRIMARY KEY,"
                                + " value TEXT NOT NULL)");
                sql.executeUpdate("PRAGMA user_version = " + SCHEMA);
            }
            int encrypted = protectSaved(connection, version < 2);
            sql.executeUpdate("PRAGMA user_version = " + SCHEMA);
            connection.commit();
            if (encrypted > 0) {
                // Rebuilds the file so the replaced plaintext does not stay in free pages.
                try {
                    connection.setAutoCommit(true);
                    sql.execute("VACUUM");
                } catch (SQLException ignored) {
                    // Secure delete still keeps new changes from leaving copies.
                }
            }
        }
        restrictToUser(database);
        initialized = true;
    }

    /**
     * Encrypts secrets saved before encryption or where DPAPI was unavailable.
     *
     * @return number of values encrypted
     */
    private static int protectSaved(Connection connection, boolean legacy) throws SQLException {
        if (!legacy && !Dpapi.available()) return 0;
        record Row(long account, String name, String value) {}
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement sql =
                connection.prepareStatement(
                        "SELECT account_id, name, value FROM account_settings WHERE name IN (?, ?,"
                                + " ?)")) {
            int index = 1;
            for (String name : SECRETS) sql.setString(index++, name);
            try (ResultSet result = sql.executeQuery()) {
                while (result.next()) {
                    String value = result.getString(3);
                    if (legacy || !value.startsWith(PROTECTED))
                        rows.add(new Row(result.getLong(1), result.getString(2), value));
                }
            }
        }
        int encrypted = 0;
        for (Row row : rows) {
            String value = conceal(legacy ? row.value() : reveal(row.value()));
            if (value.equals(row.value())) continue;
            update(
                    connection,
                    "UPDATE account_settings SET value = ? WHERE account_id = ? AND name = ?",
                    value,
                    row.account(),
                    row.name());
            encrypted++;
        }
        return encrypted;
    }

    /** A secret as stored: DPAPI-encrypted, or plaintext where DPAPI is unavailable. */
    private static String conceal(String value) {
        if (Dpapi.available()) {
            try {
                byte[] encrypted = Dpapi.protect(value.getBytes(StandardCharsets.UTF_8));
                return PROTECTED + Base64.getEncoder().encodeToString(encrypted);
            } catch (IllegalStateException failed) {
                // Kept as plaintext rather than lost.
            }
        }
        return value.startsWith(PROTECTED) || value.startsWith(PLAIN) ? PLAIN + value : value;
    }

    /**
     * A stored secret in plaintext, or null when it was encrypted by another Windows user or on
     * another computer. Values saved before encryption are returned as they are.
     */
    private static String reveal(String stored) {
        if (stored.startsWith(PLAIN)) return stored.substring(PLAIN.length());
        if (!stored.startsWith(PROTECTED)) return stored;
        try {
            byte[] encrypted = Base64.getDecoder().decode(stored.substring(PROTECTED.length()));
            return new String(Dpapi.unprotect(encrypted), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | IllegalStateException unreadable) {
            return null;
        }
    }

    private Connection open() throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.setBusyTimeout(5000);
        config.enforceForeignKeys(true);
        // Deleted and replaced values (passwords included) are overwritten, not left in the file.
        config.setPragma(SQLiteConfig.Pragma.SECURE_DELETE, "true");
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        Connection connection = config.createConnection("jdbc:sqlite:" + database);
        try {
            connection.setAutoCommit(false);
            return connection;
        } catch (SQLException exception) {
            connection.close();
            throw exception;
        }
    }

    private static String stored(Connection connection, String login) throws SQLException {
        if (login == null || login.isBlank()) return null;
        try (PreparedStatement sql =
                connection.prepareStatement("SELECT login FROM accounts WHERE login = ?")) {
            sql.setString(1, login.trim());
            try (ResultSet row = sql.executeQuery()) {
                return row.next() ? row.getString(1) : null;
            }
        }
    }

    private static long id(Connection connection, String login) throws SQLException {
        try (PreparedStatement sql =
                connection.prepareStatement("SELECT account_id FROM accounts WHERE login = ?")) {
            sql.setString(1, login);
            try (ResultSet row = sql.executeQuery()) {
                if (!row.next()) throw new SQLException("Учётная запись не найдена: " + login);
                return row.getLong(1);
            }
        }
    }

    private static Properties read(Connection connection, String login) throws SQLException {
        String saved = stored(connection, login);
        if (saved == null) return null;
        Properties values = new Properties();
        try (PreparedStatement sql =
                connection.prepareStatement(
                        "SELECT name, value FROM account_settings WHERE account_id = ?")) {
            sql.setLong(1, id(connection, saved));
            try (ResultSet rows = sql.executeQuery()) {
                while (rows.next()) {
                    String name = rows.getString(1);
                    String value = rows.getString(2);
                    // A secret of another Windows user or computer is left out: it must be typed
                    // again (the login screen shows an empty password).
                    if (SECRETS.contains(name)) value = reveal(value);
                    if (value != null) values.setProperty(name, value);
                }
            }
        }
        return upgradeProfile(values);
    }

    /** Stored secrets this Windows user cannot decrypt, by name, as they are stored. */
    private static Map<String, String> unreadable(Connection connection, long id)
            throws SQLException {
        Map<String, String> values = new HashMap<>();
        try (PreparedStatement sql =
                connection.prepareStatement(
                        "SELECT name, value FROM account_settings WHERE account_id = ?")) {
            sql.setLong(1, id);
            try (ResultSet rows = sql.executeQuery()) {
                while (rows.next())
                    if (SECRETS.contains(rows.getString(1)) && reveal(rows.getString(2)) == null)
                        values.put(rows.getString(1), rows.getString(2));
            }
        }
        return values;
    }

    private static String write(Connection connection, String login, Properties values)
            throws SQLException {
        try (PreparedStatement sql =
                connection.prepareStatement(
                        "INSERT INTO accounts (login, updated_at) VALUES (?, ?) ON CONFLICT(login)"
                                + " DO UPDATE SET login = excluded.login, updated_at ="
                                + " excluded.updated_at")) {
            sql.setString(1, login);
            sql.setLong(2, Instant.now().toEpochMilli());
            sql.executeUpdate();
        }
        long id = id(connection, login);
        // Secrets of another Windows user that the new settings do not replace stay as they are,
        // so a database copied back to its own user still has them.
        Map<String, String> kept = unreadable(connection, id);
        update(connection, "DELETE FROM account_settings WHERE account_id = ?", id);
        try (PreparedStatement sql =
                connection.prepareStatement(
                        "INSERT INTO account_settings (account_id, name, value) VALUES (?, ?,"
                                + " ?)")) {
            for (String name : values.stringPropertyNames()) {
                String value = values.getProperty(name);
                sql.setLong(1, id);
                sql.setString(2, name);
                sql.setString(3, SECRETS.contains(name) ? conceal(value) : value);
                sql.addBatch();
            }
            for (Map.Entry<String, String> secret : kept.entrySet()) {
                if (values.containsKey(secret.getKey())) continue;
                sql.setLong(1, id);
                sql.setString(2, secret.getKey());
                sql.setString(3, secret.getValue());
                sql.addBatch();
            }
            sql.executeBatch();
        }
        return login;
    }

    private static Map<String, String> preferenceValues(Connection connection) throws SQLException {
        Map<String, String> values = new HashMap<>();
        try (Statement sql = connection.createStatement();
                ResultSet rows = sql.executeQuery("SELECT name, value FROM login_preferences")) {
            while (rows.next()) values.put(rows.getString(1), rows.getString(2));
        }
        return values;
    }

    private static void preference(Connection connection, String name, String value)
            throws SQLException {
        try (PreparedStatement sql =
                connection.prepareStatement(
                        "INSERT INTO login_preferences (name, value) VALUES (?, ?)")) {
            sql.setString(1, name);
            sql.setString(2, value);
            sql.executeUpdate();
        }
    }

    private static void update(Connection connection, String statement, Object... parameters)
            throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(statement)) {
            for (int i = 0; i < parameters.length; i++) sql.setObject(i + 1, parameters[i]);
            sql.executeUpdate();
        }
    }
}
