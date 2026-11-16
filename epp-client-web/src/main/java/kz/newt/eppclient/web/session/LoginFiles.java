package kz.newt.eppclient.web.session;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.EppConfigFile;
import kz.newt.eppclient.profile.ProfilePreference;

/**
 * One file per account: {@code profiles/<login>.properties} holds the server settings together with
 * the login and password. Legacy installations used {@code profileN.properties} plus a shared
 * {@code secrets.properties}; {@link #migrateLegacy()} converts them once and keeps the originals
 * in {@code old/}.
 */
public final class LoginFiles {
    public static final String PROFILES = "profiles";
    private static final String BACKUP = "old";
    private static final String LOGIN = "credentials.login";
    private static final String PASSWORD = "credentials.password";
    private static final Pattern NUMBER =
            Pattern.compile("profile([1-9][0-9]*)\\.properties", Pattern.CASE_INSENSITIVE);

    public record Preferences(Path profile, boolean autoLogin) {}

    private final Path root;

    public LoginFiles(Path root) {
        this.root = root.toAbsolutePath().normalize();
        try {
            migrateLegacy();
        } catch (IOException | RuntimeException ignored) {
            // Legacy files remain readable through EppConfigFile.load; migration is retried on
            // refresh.
        }
    }

    public Path directory() {
        return root;
    }

    /** Returns the directory opened by the profile-folder action. */
    public Path profilesDirectory() {
        return root.resolve(PROFILES);
    }

    public List<Path> profiles() {
        Path directory = profilesDirectory();
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return List.of();
        try (var files = Files.list(directory)) {
            return files.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(
                            p ->
                                    p.getFileName()
                                            .toString()
                                            .toLowerCase(Locale.ROOT)
                                            .endsWith(".properties"))
                    .map(p -> p.toAbsolutePath().normalize())
                    .sorted(
                            Comparator.comparingInt(LoginFiles::number)
                                    .thenComparing(
                                            p -> p.getFileName().toString(),
                                            String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось прочитать каталог профилей", exception);
        }
    }

    private static int number(Path file) {
        Matcher match = NUMBER.matcher(file.getFileName().toString());
        if (match.matches()) {
            try {
                return Integer.parseInt(match.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return Integer.MAX_VALUE;
    }

    private Path requireProfile(Path profile) {
        Path normalized = profile == null ? null : profile.toAbsolutePath().normalize();
        if (!profiles().contains(normalized))
            throw new IllegalArgumentException("Требуется существующий профиль");
        return normalized;
    }

    public EppConfigFile load(Path profile) throws IOException {
        return loadAny(requireProfile(profile));
    }

    /**
     * Reads a profile in either layout: credentials in the file itself, or (older installations)
     * namespaced in the shared secrets.properties.
     */
    public static EppConfigFile loadAny(Path file) throws IOException {
        Properties values = EppConfigFile.read(file);
        return hasCredentials(values) ? EppConfigFile.of(file, values) : EppConfigFile.load(file);
    }

    private static boolean hasCredentials(Properties values) {
        return !values.getProperty(LOGIN, "").isBlank();
    }

    /** The file of one account: {@code profiles/<login>.properties}, whether it exists or not. */
    public Path profileFor(String login) {
        String name = login.trim().replaceAll("[^\\p{L}\\p{N}._-]", "_");
        if (name.isBlank() || name.chars().allMatch(c -> c == '.'))
            throw new IllegalArgumentException("Логин не подходит для имени файла");
        return profilesDirectory().resolve(name + ".properties").toAbsolutePath().normalize();
    }

    /** A profile without credentials, such as the example shipped with the Windows image. */
    public boolean isTemplate(Path profile) {
        try {
            return profile != null && !hasCredentials(EppConfigFile.read(profile));
        } catch (IOException | RuntimeException exception) {
            return false;
        }
    }

    /** Another profile for the same server, so typed logins inherit its TLS settings. */
    public Path profileForHost(String host) {
        for (Path file : profiles()) {
            try {
                if (EppConfigFile.read(file).getProperty("server.host", "").trim().equals(host))
                    return file;
            } catch (IOException | RuntimeException ignored) {
                // Unreadable files are excluded from profile matching.
            }
        }
        return null;
    }

    public static EppClientConfig manual(String login, String password, String host, int port) {
        return EppClientConfig.builder()
                .host(host)
                .port(port)
                .credentials(login, password)
                .profile(ProfilePreference.parse("kaznic:2026"))
                .build();
    }

    public Preferences preferences() throws IOException {
        List<Path> available = profiles();
        Path file = root.resolve("login.properties");
        Path selected = null;
        boolean auto = false;
        if (Files.isRegularFile(file)) {
            Properties values = EppConfigFile.read(file);
            String remembered = values.getProperty("login.profile", "");
            if (!remembered.isBlank()) {
                Path candidate = root.resolve(remembered).normalize();
                if (available.contains(candidate)) selected = candidate;
            }
            auto = Boolean.parseBoolean(values.getProperty("login.auto", "false"));
        } else if (!available.isEmpty()) {
            selected = available.getFirst();
            auto =
                    Boolean.parseBoolean(
                            EppConfigFile.read(selected).getProperty("login.auto", "false"));
        }
        if (auto && selected != null) {
            EppClientConfig config = load(selected).client();
            auto = !config.login().isBlank() && !config.password().isEmpty();
        } else auto = false;
        return new Preferences(selected, auto);
    }

    public void savePreferences(Path profile, boolean autoLogin) throws IOException {
        Properties values = new Properties();
        if (profile != null) values.setProperty("login.profile", relative(requireProfile(profile)));
        values.setProperty("login.auto", Boolean.toString(autoLogin && profile != null));
        EppConfigFile.write(root.resolve("login.properties"), values);
    }

    public Path automatic() throws IOException {
        Preferences saved = preferences();
        return saved.autoLogin() ? saved.profile() : null;
    }

    /**
     * Writes {@code profiles/<login>.properties}: an existing file of this login is updated,
     * otherwise TLS and other server settings are copied from {@code base}. A credential-less
     * template used as the base is moved to {@code old/}, so one account keeps one file.
     */
    public synchronized Path saveProfile(
            String login, String password, String host, int port, Path base) throws IOException {
        manual(login, password, host, port);
        if (login.isBlank() || password.isEmpty())
            throw new IllegalArgumentException("Требуются логин и пароль");
        Path target = profileFor(login);
        Properties settings = new Properties();
        if (Files.isRegularFile(target)) settings.putAll(EppConfigFile.read(target));
        else if (base != null) settings.putAll(loadAny(requireProfile(base)).properties());
        else settings.setProperty("server.profile", "kaznic:2026");
        settings.remove("login.auto");
        settings.setProperty("server.host", host.trim());
        settings.setProperty("server.port", Integer.toString(port));
        settings.setProperty(LOGIN, login.trim());
        settings.setProperty(PASSWORD, password);
        EppConfigFile.write(target, settings);
        if (base != null && !base.toAbsolutePath().normalize().equals(target) && isTemplate(base))
            backup(base, PROFILES);
        return target;
    }

    /** The file holding this profile's password: the profile itself or secrets.properties. */
    public static Path passwordFile(Path profile) {
        try {
            return hasCredentials(EppConfigFile.read(profile))
                    ? profile
                    : EppConfigFile.secretsFile(profile);
        } catch (IOException | RuntimeException exception) {
            return profile;
        }
    }

    /**
     * Persists a registry-accepted password in the profile or its legacy secrets file.
     *
     * @param profile active server profile
     * @param newPassword password accepted by the registry
     * @return updated credentials file
     * @throws IOException if the credentials file cannot be read or updated
     */
    public synchronized Path replacePassword(Path profile, String newPassword) throws IOException {
        Properties values = EppConfigFile.read(profile);
        if (!hasCredentials(values)) {
            EppConfigFile.replacePassword(profile, newPassword);
            return EppConfigFile.secretsFile(profile);
        }
        if (newPassword == null || newPassword.isEmpty())
            throw new IllegalArgumentException("New password is required");
        values.setProperty(PASSWORD, newPassword);
        EppConfigFile.write(profile, values);
        return profile;
    }

    /**
     * Converts {@code profileN.properties} + {@code secrets.properties} into one file per login.
     * Originals go to {@code old/}; a second file of an already converted login is only backed up.
     */
    public synchronized void migrateLegacy() throws IOException {
        Path secretsFile = root.resolve("secrets.properties");
        if (!Files.isRegularFile(secretsFile)) return;
        Properties secrets = EppConfigFile.read(secretsFile);
        Map<String, String> renamed = new HashMap<>();
        boolean changed = false;
        for (Path file : profiles()) {
            Properties raw = EppConfigFile.read(file);
            if (hasCredentials(raw)) continue;
            String prefix = EppConfigFile.secretPrefix(file);
            String login = secrets.getProperty(prefix + LOGIN, "").trim();
            if (login.isEmpty()) continue;
            if (!changed) {
                backupCopy(secretsFile);
                changed = true;
            }
            Properties merged = new Properties();
            merged.putAll(raw);
            merged.remove("login.auto");
            for (String key : List.copyOf(secrets.stringPropertyNames())) {
                if (key.startsWith(prefix)) {
                    merged.setProperty(key.substring(prefix.length()), secrets.getProperty(key));
                    secrets.remove(key);
                }
            }
            Path target = profileFor(login);
            if (!Files.exists(target)) EppConfigFile.write(target, merged);
            if (!target.equals(file)) backup(file, PROFILES);
            else EppConfigFile.write(target, merged);
            renamed.put(relative(file), relative(target));
        }
        if (!changed) return;
        if (secrets.isEmpty()) Files.delete(secretsFile);
        else EppConfigFile.write(secretsFile, secrets);
        Path preferences = root.resolve("login.properties");
        if (Files.isRegularFile(preferences)) {
            Properties values = EppConfigFile.read(preferences);
            String remembered = values.getProperty("login.profile", "").replace('\\', '/');
            if (renamed.containsKey(remembered)) {
                values.setProperty("login.profile", renamed.get(remembered));
                EppConfigFile.write(preferences, values);
            }
        }
    }

    /** Moves a file into old/<folder>/, never overwriting an earlier backup. */
    private void backup(Path file, String folder) throws IOException {
        Path target = freeName(root.resolve(BACKUP).resolve(folder), file.getFileName().toString());
        Files.createDirectories(target.getParent());
        Files.move(file, target);
    }

    private void backupCopy(Path file) throws IOException {
        Path target = freeName(root.resolve(BACKUP), file.getFileName().toString());
        Files.createDirectories(target.getParent());
        Files.copy(file, target, StandardCopyOption.COPY_ATTRIBUTES);
    }

    private static Path freeName(Path directory, String name) {
        Path candidate = directory.resolve(name);
        for (int copy = 2; Files.exists(candidate); copy++)
            candidate = directory.resolve(name.replaceFirst("(\\.[^.]*)?$", "-" + copy + "$1"));
        return candidate;
    }

    public String relative(Path file) {
        return root.relativize(file.toAbsolutePath().normalize()).toString().replace('\\', '/');
    }
}
