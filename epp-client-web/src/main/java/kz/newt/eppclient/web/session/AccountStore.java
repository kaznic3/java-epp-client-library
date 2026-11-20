package kz.newt.eppclient.web.session;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import kz.newt.eppclient.EppConfigFile;
import org.sqlite.SQLiteConfig;

/**
 * Saved EPP accounts in {@code accounts.sqlite}: one row per login with its server, TLS and
 * credential settings as name/value pairs, plus the login-screen preferences. Relative TLS store
 * paths resolve against the settings directory.
 *
 * <p>Profiles of earlier versions ({@code profiles/<login>.properties}, {@code profileN.properties}
 * with {@code secrets.properties}, {@code login.properties}) are imported by {@link #importFiles()}
 * and moved to {@code old/}. A {@code .properties} file without credentials stays in {@code
 * profiles/} as a server template for new accounts.
 */
public final class AccountStore {
    public static final String DATABASE = "accounts.sqlite";
    private static final String PROFILES = "profiles";
    private static final String BACKUP = "old";
    private static final String LOGIN = "credentials.login";
    private static final String PASSWORD = "credentials.password";
    private static final int SCHEMA = 1;

    public record Preferences(String account, boolean autoLogin) {}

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
     * account or a template of the same server; null when nothing matches.
     */
    public Properties baseFor(String selected, String host) throws IOException {
        if (selected != null) {
            Properties values = settings(selected);
            if (values != null) return values;
        }
        String server = host == null ? "" : host.trim();
        for (String login : accounts()) {
            Properties values = settings(login);
            if (values != null && server.equals(values.getProperty("server.host", "").trim()))
                return values;
        }
        for (Properties template : templates())
            if (server.equals(template.getProperty("server.host", "").trim())) return template;
        return null;
    }

    /** The first server template in {@code profiles/}, for example the shipped testepp. */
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
                if (!hasCredentials(values)) templates.add(rebase(values, directory));
            }
        } catch (IOException | RuntimeException ignored) {
            // Unreadable templates only lose their prefill.
        }
        return templates;
    }

    /** Settings of a new or changed account: {@code base} server settings plus the four fields. */
    public static Properties configure(
            Properties base, String login, String password, String host, int port) {
        Properties values = new Properties();
        if (base != null) values.putAll(base);
        else values.setProperty("server.profile", "kaznic:2026");
        values.remove("login.auto");
        values.setProperty("server.host", host.trim());
        values.setProperty("server.port", Integer.toString(port));
        values.setProperty(LOGIN, login.trim());
        values.setProperty(PASSWORD, password);
        return values;
    }

    /** TLS on, or plaintext as the KazNIC test server requires. */
    public static void tls(Properties values, boolean enabled) {
        values.setProperty("server.tls", Boolean.toString(enabled));
        values.setProperty("server.allowPlaintextForOte", Boolean.toString(!enabled));
    }

    public static boolean tls(Properties values) {
        return values == null || !"false".equalsIgnoreCase(values.getProperty("server.tls", ""));
    }

    /**
     * Adds the account named by {@code credentials.login} or replaces the settings of the saved
     * one.
     *
     * @return the saved login
     */
    public String save(Properties values) throws IOException {
        EppConfigFile.parseClient(values, root);
        String login = values.getProperty(LOGIN, "").trim();
        if (login.isEmpty() || values.getProperty(PASSWORD, "").isEmpty())
            throw new IllegalArgumentException("Требуются логин и пароль");
        return transaction(connection -> write(connection, login, values));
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
                        return new Preferences(logins.isEmpty() ? null : logins.getFirst(), false);
                    }
                    Properties values = read(connection, account);
                    boolean auto =
                            Boolean.parseBoolean(saved.get("auto"))
                                    && !values.getProperty(LOGIN, "").isBlank()
                                    && !values.getProperty(PASSWORD, "").isEmpty();
                    return new Preferences(account, auto);
                });
    }

    public void savePreferences(String account, boolean autoLogin) throws IOException {
        transaction(
                connection -> {
                    String saved = account == null ? null : stored(connection, account);
                    if (account != null && saved == null)
                        throw new IllegalArgumentException("Требуется сохранённая учётная запись");
                    update(connection, "DELETE FROM login_preferences");
                    if (saved != null) preference(connection, "account", saved);
                    preference(connection, "auto", Boolean.toString(autoLogin && saved != null));
                    return null;
                });
    }

    /** The account to log in with on startup, or null. */
    public String automatic() throws IOException {
        Preferences saved = preferences();
        return saved.autoLogin() ? saved.account() : null;
    }

    /**
     * Imports {@code profiles/*.properties} files that hold credentials (inline or in the legacy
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
        boolean secretsUsed = false;
        int added = 0;
        for (Path file : propertiesFiles(directory)) {
            Properties values = EppConfigFile.read(file);
            if (!hasCredentials(values)) {
                String prefix = EppConfigFile.secretPrefix(file);
                for (String key : secrets.stringPropertyNames())
                    if (key.startsWith(prefix))
                        values.setProperty(
                                key.substring(prefix.length()), secrets.getProperty(key));
                if (!hasCredentials(values)) continue;
                secretsUsed = true;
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
            if (fresh) added++;
            imported.put(relative(file), login);
            backup(file, PROFILES);
        }
        if (secretsUsed) backup(secretsFile, "");
        if (Files.isRegularFile(preferencesFile)) {
            Properties remembered = EppConfigFile.read(preferencesFile);
            String login =
                    imported.get(remembered.getProperty("login.profile", "").replace('\\', '/'));
            boolean unset = transaction(connection -> preferenceValues(connection).isEmpty());
            if (login != null && unset)
                savePreferences(login, Boolean.parseBoolean(remembered.getProperty("login.auto")));
            backup(preferencesFile, "");
        }
        return added;
    }

    /**
     * Reads a profile file given with {@code -Depp.config}: credentials in the file itself or, in
     * older installations, in the shared secrets.properties.
     */
    public static EppConfigFile loadFile(Path file) throws IOException {
        Properties values = EppConfigFile.read(file);
        return hasCredentials(values) ? EppConfigFile.of(file, values) : EppConfigFile.load(file);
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

    /** Moves a file into old/<folder>/, never overwriting an earlier backup. */
    private void backup(Path file, String folder) throws IOException {
        Path directory = root.resolve(BACKUP).resolve(folder);
        String name = file.getFileName().toString();
        Path target = directory.resolve(name);
        for (int copy = 2; Files.exists(target); copy++)
            target = directory.resolve(name.replaceFirst("(\\.[^.]*)?$", "-" + copy + "$1"));
        Files.createDirectories(directory);
        Files.move(file, target);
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
            connection.commit();
        }
        initialized = true;
    }

    private Connection open() throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.setBusyTimeout(5000);
        config.enforceForeignKeys(true);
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
                while (rows.next()) values.setProperty(rows.getString(1), rows.getString(2));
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
        update(connection, "DELETE FROM account_settings WHERE account_id = ?", id);
        try (PreparedStatement sql =
                connection.prepareStatement(
                        "INSERT INTO account_settings (account_id, name, value) VALUES (?, ?,"
                                + " ?)")) {
            for (String name : values.stringPropertyNames()) {
                sql.setLong(1, id);
                sql.setString(2, name);
                sql.setString(3, values.getProperty(name));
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
