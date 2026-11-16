package kz.newt.eppclient.web.session;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.EppConfigFile;
import kz.newt.eppclient.profile.ProfilePreference;

/** Server profiles are separate from the installation's single secrets.properties file. */
public final class LoginFiles {
    public static final String PROFILES = "profiles";
    private static final Pattern NUMBER =
            Pattern.compile("profile([1-9][0-9]*)\\.properties", Pattern.CASE_INSENSITIVE);

    public record Preferences(Path profile, boolean autoLogin) {}

    private final Path root;

    public LoginFiles(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public Path directory() {
        return root;
    }

    public List<Path> profiles() {
        Path directory = root.resolve(PROFILES);
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return List.of();
        try (var files = Files.list(directory)) {
            return files.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(
                            p ->
                                    p.getFileName()
                                            .toString()
                                            .toLowerCase(java.util.Locale.ROOT)
                                            .endsWith(".properties"))
                    .sorted(
                            Comparator.comparingInt(LoginFiles::number)
                                    .thenComparing(
                                            p -> p.getFileName().toString(),
                                            String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось прочитать profiles", exception);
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
            throw new IllegalArgumentException("Выберите существующий профиль");
        return normalized;
    }

    public EppConfigFile load(Path profile) throws IOException {
        return EppConfigFile.load(requireProfile(profile));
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

    /** Saves the visible server fields and separately updates namespaced credentials. */
    public synchronized Path saveProfile(
            Path profile, String login, String password, String host, int port) throws IOException {
        manual(login, password, host, port);
        if (login.isBlank() || password.isEmpty())
            throw new IllegalArgumentException("Укажите логин и пароль");
        Path target = profile == null ? nextProfile() : requireProfile(profile);
        Properties settings = profile == null ? new Properties() : EppConfigFile.read(target);
        if (profile == null) settings.setProperty("server.profile", "kaznic:2026");
        settings.setProperty("server.host", host.trim());
        settings.setProperty("server.port", Integer.toString(port));
        settings.setProperty("login.auto", "true");
        Properties secrets = new Properties();
        for (String key : List.copyOf(settings.stringPropertyNames())) {
            if (EppConfigFile.isSecret(key))
                secrets.setProperty(key, (String) settings.remove(key));
        }
        secrets.setProperty("credentials.login", login);
        secrets.setProperty("credentials.password", password);
        EppConfigFile.updateSecrets(target, secrets);
        EppConfigFile.write(target, settings);
        return target;
    }

    private Path nextProfile() {
        for (int number = 1; ; number++) {
            Path file = root.resolve(PROFILES).resolve("profile" + number + ".properties");
            if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) return file;
        }
    }

    public String relative(Path file) {
        return root.relativize(file.toAbsolutePath().normalize()).toString().replace('\\', '/');
    }
}
