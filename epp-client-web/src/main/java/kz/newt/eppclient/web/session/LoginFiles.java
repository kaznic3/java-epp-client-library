package kz.newt.eppclient.web.session;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import kz.newt.eppclient.EppConfigFile;

/**
 * Local login files in private-input. The account and the profile are chosen on the login screen;
 * TLS and demoinfo are picked automatically and edited by hand:
 *
 * <pre>
 * accounts/NAME.properties  credentials.login, credentials.password
 * profiles/NAME.properties  server.host, server.port, server.profile, timeouts, rdap.*
 * tls/NAME.properties       same name as the profile, else default.properties, else the only file
 * demoinfo/NAME.properties  same name as the account, else default.properties, else the only file
 * login.properties          last account and profile, auto-login flag; never a password
 * </pre>
 */
public final class LoginFiles {
    public static final String ACCOUNTS = "accounts";
    public static final String PROFILES = "profiles";
    public static final String TLS = "tls";
    public static final String DEMOINFO = "demoinfo";
    private static final String DEFAULT = "default.properties";
    private static final int MAX_FILE_BYTES = 64 * 1024;

    /** Files of one login; tls and demoinfo are null when there is no matching file. */
    public record Selection(Path account, Path profile, Path tls, Path demoinfo) {}

    public record Preferences(Path account, Path profile, boolean autoLogin) {}

    private final Path root;

    public LoginFiles(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public Path directory() {
        return root;
    }

    public List<Path> accounts() {
        return propertiesFiles(root.resolve(ACCOUNTS));
    }

    public List<Path> profiles() {
        return propertiesFiles(root.resolve(PROFILES));
    }

    /** Validates the chosen files and adds the TLS and demoinfo files that belong to them. */
    public Selection select(Path account, Path profile) {
        if (account == null || !accounts().contains(normalize(account)))
            throw new IllegalArgumentException("Выберите файл аккаунта из папки accounts");
        return new Selection(
                normalize(account), profile(profile), tlsFor(profile), demoinfoFor(name(account)));
    }

    /** Selection for a login typed by hand: demoinfo is matched by the login name. */
    public Selection typed(String login, Path profile) {
        return new Selection(
                null, profile(profile), tlsFor(profile), demoinfoFor(login + ".properties"));
    }

    public EppConfigFile load(Selection selection) throws IOException {
        return EppConfigFile.load(
                selection.account(), selection.profile(), selection.tls(), selection.demoinfo());
    }

    private Path profile(Path profile) {
        if (profile == null || !profiles().contains(normalize(profile)))
            throw new IllegalArgumentException("Выберите профиль сервера из папки profiles");
        return normalize(profile);
    }

    public Path tlsFor(Path profile) {
        return profile == null ? null : matching(TLS, name(profile));
    }

    public Path demoinfoFor(String fileName) {
        return matching(DEMOINFO, fileName);
    }

    private Path matching(String directory, String fileName) {
        List<Path> files = propertiesFiles(root.resolve(directory));
        for (String wanted : List.of(fileName, DEFAULT)) {
            for (Path file : files) {
                if (file.getFileName().toString().equalsIgnoreCase(wanted)) return file;
            }
        }
        return files.size() == 1 ? files.getFirst() : null;
    }

    /** Login stored in an account file, for labels; the password is never read out. */
    public String login(Path account) {
        try {
            return EppConfigFile.read(account).getProperty("credentials.login", "").trim();
        } catch (IOException | IllegalArgumentException exception) {
            return "";
        }
    }

    /** Server values of a profile file; missing values stay empty. */
    public Properties profileValues(Path profile) {
        try {
            return EppConfigFile.read(profile);
        } catch (IOException | IllegalArgumentException exception) {
            return new Properties();
        }
    }

    public Preferences preferences() throws IOException {
        Path file = root.resolve("login.properties");
        if (!Files.isRegularFile(file)) return new Preferences(null, null, false);
        Properties properties = EppConfigFile.read(file);
        Path account = known(properties.getProperty("login.account", ""), accounts());
        Path profile = known(properties.getProperty("login.profile", ""), profiles());
        boolean auto = Boolean.parseBoolean(properties.getProperty("login.auto", "false"));
        return new Preferences(account, profile, auto);
    }

    /** Remembers the last choice; an absent account (typed login) only keeps the profile. */
    public void savePreferences(Path account, Path profile, boolean autoLogin) throws IOException {
        Properties properties = new Properties();
        if (account != null) properties.setProperty("login.account", relative(account));
        if (profile != null) properties.setProperty("login.profile", relative(profile));
        properties.setProperty("login.auto", String.valueOf(autoLogin && account != null));
        write(root.resolve("login.properties"), properties);
    }

    /** The selection for auto-login, or null when it is off or its files are gone. */
    public Selection automatic() throws IOException {
        Preferences preferences = preferences();
        if (!preferences.autoLogin()
                || preferences.account() == null
                || preferences.profile() == null) return null;
        return select(preferences.account(), preferences.profile());
    }

    /**
     * Copies an account file chosen in the browser into accounts/; existing files stay as they are.
     */
    public Path importAccount(String fileName, byte[] bytes) throws IOException {
        String name = safeName(fileName);
        if (bytes.length > MAX_FILE_BYTES)
            throw new IllegalArgumentException("Максимальный размер — 64 КиБ");
        Properties properties = new Properties();
        properties.load(new StringReader(new String(bytes, StandardCharsets.UTF_8)));
        if (properties.getProperty("credentials.login", "").isBlank()
                || !properties.containsKey("credentials.password"))
            throw new IllegalArgumentException(
                    "В файле аккаунта нужны credentials.login и credentials.password");
        for (String key : properties.stringPropertyNames()) {
            if (!key.startsWith("credentials."))
                throw new IllegalArgumentException(
                        "В файле аккаунта есть лишнее поле "
                                + key
                                + ": сервер задаётся в profiles");
        }
        Path target = root.resolve(ACCOUNTS).resolve(name);
        Files.createDirectories(target.getParent());
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            if (Files.isSymbolicLink(target)
                    || !java.util.Arrays.equals(Files.readAllBytes(target), bytes))
                throw new IOException("В accounts уже есть другой файл " + name);
        } else Files.write(target, bytes, StandardOpenOption.CREATE_NEW);
        return target;
    }

    /** Saves a typed login as accounts/LOGIN.properties; an existing file is never replaced. */
    public Path saveAccount(String login, String password) throws IOException {
        String name = safeName(login.replaceAll("[^A-Za-z0-9._-]", "_") + ".properties");
        Path target = root.resolve(ACCOUNTS).resolve(name);
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS))
            throw new IOException(
                    "Файл accounts/" + name + " уже есть: выберите его в списке аккаунтов");
        Properties properties = new Properties();
        properties.setProperty("credentials.login", login);
        properties.setProperty("credentials.password", password);
        Files.createDirectories(target.getParent());
        Files.writeString(
                target, text(properties), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        return target;
    }

    public String relative(Path file) {
        return root.relativize(normalize(file)).toString().replace('\\', '/');
    }

    private Path known(String value, List<Path> candidates) {
        if (value.isBlank()) return null;
        Path path = root.resolve(value.trim()).normalize();
        return candidates.contains(path) ? path : null;
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }

    private static String name(Path path) {
        return path.getFileName().toString();
    }

    private static List<Path> propertiesFiles(Path directory) {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return List.of();
        try (var files = Files.list(directory)) {
            return files.filter(
                            path ->
                                    path.getFileName()
                                            .toString()
                                            .toLowerCase(Locale.ROOT)
                                            .endsWith(".properties"))
                    .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .map(LoginFiles::normalize)
                    .sorted()
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось прочитать папку " + directory.getFileName(), exception);
        }
    }

    private static String safeName(String name) {
        if (name == null
                || name.isBlank()
                || name.startsWith(".")
                || name.contains("/")
                || name.contains("\\")
                || name.contains(":")) throw new IllegalArgumentException("Недопустимое имя файла");
        if (!name.toLowerCase(Locale.ROOT).endsWith(".properties"))
            throw new IllegalArgumentException("Нужен файл .properties");
        return name;
    }

    private static String text(Properties properties) throws IOException {
        StringWriter writer = new StringWriter();
        properties.store(writer, "KazNIC EPP local settings (UTF-8)");
        return writer.toString();
    }

    private static void write(Path path, Properties properties) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), ".login-", ".tmp");
        try {
            Files.writeString(temporary, text(properties), StandardCharsets.UTF_8);
            try {
                Files.move(
                        temporary,
                        path,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
