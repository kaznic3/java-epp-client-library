package kz.newt.eppclient.web.session;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import kz.newt.eppclient.EppClient;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.EppConfigFile;
import kz.newt.eppclient.EppPreparedRequest;
import kz.newt.eppclient.EppSessionFactory;
import kz.newt.eppclient.EppWireExchange;
import kz.newt.eppclient.EppWireGreeting;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.AccountInfo;
import kz.newt.eppclient.kaznic.v2026.DigitalSignature;
import kz.newt.eppclient.kaznic.v2026.Kaznic2026Profile;
import kz.newt.eppclient.kaznic.v2026.KaznicCommandFactory;
import kz.newt.eppclient.kaznic.v2026.RegistrantIdentityDocument;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.xml.StandardExtensions;
import kz.newt.rdap.RdapClient;
import kz.newt.rdap.RdapSummary;
import org.springframework.stereotype.Service;

/** Owns the one active, blocking EPP session on a dedicated worker thread. */
@Service
public final class EppConnectionService {
    public enum Phase {
        DISCONNECTED,
        CONNECTING,
        AUTHENTICATED,
        ERROR
    }

    public record Status(Phase phase, String message, String login, String host, String profile) {
        public boolean connected() {
            return phase == Phase.AUTHENTICATED;
        }
    }

    public record IdentityDocumentResult(
            RegistrantIdentityDocument document,
            EppWireExchange<DomainInfoResult> domainInfo,
            EppWireExchange<ContactInfoResult> contactInfo) {}

    public record RdapLookupResult(RdapClient.Response response, List<String> summary) {}

    /**
     * Outcome of a login with newPW. The request XML is redacted; {@code fileError} is set when the
     * registry accepted the password but the account file could not be updated.
     */
    public record PasswordChangeResult(
            EppWireExchange<Void> exchange,
            boolean changed,
            String accountFile,
            String fileError,
            String sessionNote) {}

    private final ExecutorService worker =
            Executors.newSingleThreadExecutor(
                    task -> {
                        Thread thread = new Thread(task, "epp-session");
                        thread.setDaemon(true);
                        return thread;
                    });
    private final EppSessionFactory factory = new EppSessionFactory();
    private final Path configDirectory = locateConfigDirectory();
    private final LoginFiles loginFiles = new LoginFiles(configDirectory);
    private volatile Status status =
            new Status(Phase.DISCONNECTED, "Выберите аккаунт и профиль", "", "", "");
    private CompletableFuture<Status> startup = CompletableFuture.completedFuture(status);
    private volatile EppClient client;
    private volatile CheckedSupplier<ActiveFiles> activeConfig;
    private volatile Map<String, String> formDefaults = Map.of();

    private record LoginSettings(EppClientConfig client, Map<String, String> defaults) {}

    /** Settings of the active login; the source file receives a changed password. */
    private record ActiveFiles(Path source, EppClientConfig client) {}

    /** A server address typed on the login screen for this login only; null keeps the profile. */
    public record AddressOverride(String host, Integer port) {
        public static final AddressOverride NONE = new AddressOverride(null, null);

        EppClientConfig apply(EppClientConfig config) {
            return apply(config, config.login(), config.password());
        }

        EppClientConfig apply(EppClientConfig config, String login, String password) {
            boolean hostChanged = host != null && !host.isBlank();
            return EppClientConfig.builder()
                    .host(hostChanged ? host.trim() : config.host())
                    .port(port == null ? config.port() : port)
                    .tls(config.tls())
                    .allowPlaintextForOte(config.allowPlaintextForOte())
                    .connectTimeout(config.connectTimeout())
                    .readTimeout(config.readTimeout())
                    .credentials(login, password)
                    .profile(config.profile())
                    .tlsConfig(config.tlsConfig())
                    .build();
        }
    }

    @PostConstruct
    void start() {
        try {
            Path explicit = explicitConfig();
            if (explicit != null && Files.isRegularFile(explicit)) {
                startup = connectFiles(() -> EppConfigFile.load(explicit), AddressOverride.NONE);
                return;
            }
            LoginFiles.Selection automatic = loginFiles.automatic();
            if (automatic != null)
                startup = connectFiles(() -> loginFiles.load(automatic), AddressOverride.NONE);
        } catch (IOException | RuntimeException exception) {
            status = new Status(Phase.ERROR, "Автовход: " + safeMessage(exception), "", "", "");
            startup = CompletableFuture.completedFuture(status);
        }
    }

    public LoginFiles loginFiles() {
        return loginFiles;
    }

    public Status status() {
        Status current = status;
        if (current.phase() == Phase.AUTHENTICATED
                && (client == null || client.state() != EppClient.State.AUTHENTICATED)) {
            Status disconnected =
                    new Status(
                            Phase.ERROR,
                            "Соединение с EPP закрыто. Подключитесь снова.",
                            "",
                            "",
                            "");
            formDefaults = Map.of();
            status = disconnected;
            return disconnected;
        }
        return current;
    }

    public CompletableFuture<Status> startup() {
        return startup;
    }

    /** Logs in with an account file and a profile; TLS and demoinfo come with the selection. */
    public CompletableFuture<Status> connect(
            LoginFiles.Selection selection, AddressOverride address) {
        return connectFiles(() -> loginFiles.load(selection), address);
    }

    private CompletableFuture<Status> connectFiles(
            CheckedSupplier<EppConfigFile> files, AddressOverride address) {
        return login(
                () -> {
                    EppConfigFile loaded = files.get();
                    return new LoginSettings(
                            address.apply(loaded.client()), demoDefaults(loaded.properties()));
                },
                () -> {
                    EppConfigFile loaded = files.get();
                    return new ActiveFiles(loaded.source(), address.apply(loaded.client()));
                });
    }

    /**
     * Logs in with a login and password typed on the screen and the server of the chosen profile.
     * Nothing is written to disk, so the password change needs a login from an account file.
     */
    public CompletableFuture<Status> connectTyped(
            String login,
            String password,
            LoginFiles.Selection selection,
            AddressOverride address) {
        return login(
                () -> {
                    EppConfigFile loaded =
                            EppConfigFile.load(
                                    null,
                                    selection.profile(),
                                    selection.tls(),
                                    selection.demoinfo());
                    return new LoginSettings(
                            address.apply(loaded.client(), login, password),
                            demoDefaults(loaded.properties()));
                },
                null);
    }

    private CompletableFuture<Status> login(
            CheckedSupplier<LoginSettings> settings, CheckedSupplier<ActiveFiles> source) {
        formDefaults = Map.of();
        activeConfig = null;
        status = new Status(Phase.CONNECTING, "Подключение к EPP…", "", "", "");
        return submit(
                () -> {
                    closeClient();
                    try {
                        LoginSettings selected = settings.get();
                        EppClientConfig config = selected.client();
                        if (config.login().isBlank() || config.password().isEmpty())
                            throw new IllegalArgumentException(
                                    "Укажите логин и пароль в файле аккаунта");
                        EppClient opened = factory.open(config);
                        client = opened;
                        EppWireExchange<Void> login = opened.loginWithWire();
                        if (!login.reply().isSuccess()) {
                            String message =
                                    login.reply().result().code()
                                            + " "
                                            + login.reply().result().message();
                            closeClient();
                            status = new Status(Phase.ERROR, message, "", "", "");
                            return status;
                        }
                        activeConfig = source;
                        formDefaults = selected.defaults();
                        status =
                                new Status(
                                        Phase.AUTHENTICATED,
                                        "Подключено",
                                        config.login(),
                                        config.host(),
                                        opened.profileVersion());
                        return status;
                    } catch (Exception exception) {
                        closeClient();
                        status = new Status(Phase.ERROR, safeMessage(exception), "", "", "");
                        return status;
                    }
                });
    }

    /** Values explicitly marked as demo defaults in the demoinfo file of the active login. */
    public Map<String, String> formDefaults() {
        return status().connected() ? formDefaults : Map.of();
    }

    private static Map<String, String> demoDefaults(Properties properties) {
        Map<String, String> values = new java.util.HashMap<>();
        for (String key : properties.stringPropertyNames()) {
            if (key.startsWith("demo.contact.") || key.startsWith("demo.domain."))
                values.put(key, properties.getProperty(key, ""));
        }
        return Map.copyOf(values);
    }

    /** Redacted login XML with newPW; neither password reaches the browser. */
    public CompletableFuture<String> passwordPreview(String newPassword) {
        return submit(() -> requireClient().passwordChangePreview(newPassword));
    }

    /**
     * RFC 5730 accepts newPW only inside login, so the current session ends first. After 1000 the
     * active account file receives the new password; after a refusal the session is restored with
     * the unchanged password.
     */
    public CompletableFuture<PasswordChangeResult> changePassword(
            String newPassword, Status expectedSession) {
        return submit(
                () -> {
                    requireClient(expectedSession);
                    CheckedSupplier<ActiveFiles> active = activeConfig;
                    if (active == null)
                        throw new IllegalStateException(
                                "Смена пароля доступна после входа из файла аккаунта");
                    ActiveFiles loaded = active.get();
                    Path source = loaded.source();
                    EppClient.validateNewPassword(newPassword, loaded.client().password());
                    try {
                        client.logoutWithWire();
                    } catch (IOException | RuntimeException ignored) {
                        // A broken old session must not block the login that changes the password.
                    }
                    closeClient();
                    status = new Status(Phase.CONNECTING, "Смена пароля…", "", "", "");
                    EppWireExchange<Void> login;
                    try {
                        EppClient opened = factory.open(loaded.client());
                        client = opened;
                        login = opened.loginWithWire(newPassword);
                    } catch (IOException | RuntimeException exception) {
                        closeClient();
                        status = new Status(Phase.ERROR, safeMessage(exception), "", "", "");
                        throw exception;
                    }
                    String fileName = source.getFileName().toString();
                    if (!login.reply().isSuccess()) {
                        closeClient();
                        return new PasswordChangeResult(
                                login.withRedactedRequest(),
                                false,
                                fileName,
                                "",
                                restoreSession(loaded));
                    }
                    status =
                            new Status(
                                    Phase.AUTHENTICATED,
                                    "Подключено",
                                    loaded.client().login(),
                                    loaded.client().host(),
                                    client.profileVersion());
                    String fileError = "";
                    try {
                        EppConfigFile.replacePassword(source, newPassword);
                    } catch (IOException | RuntimeException exception) {
                        fileError = safeMessage(exception);
                    }
                    return new PasswordChangeResult(
                            login.withRedactedRequest(), true, fileName, fileError, "");
                });
    }

    /** Logs in again with the unchanged password after the registry refused newPW. */
    private String restoreSession(ActiveFiles loaded) {
        try {
            EppClient opened = factory.open(loaded.client());
            client = opened;
            EppWireExchange<Void> login = opened.loginWithWire();
            if (login.reply().isSuccess()) {
                status =
                        new Status(
                                Phase.AUTHENTICATED,
                                "Подключено",
                                loaded.client().login(),
                                loaded.client().host(),
                                opened.profileVersion());
                return "Сеанс восстановлен с прежним паролем.";
            }
            closeClient();
            String message = login.reply().result().code() + " " + login.reply().result().message();
            status = new Status(Phase.ERROR, message, "", "", "");
            return "Вход с прежним паролем не прошёл: " + message;
        } catch (IOException | RuntimeException exception) {
            closeClient();
            status = new Status(Phase.ERROR, safeMessage(exception), "", "", "");
            return "Не удалось восстановить сеанс: " + safeMessage(exception);
        }
    }

    public CompletableFuture<EppPreparedRequest<?>> prepare(
            String group, String operation, String identifier, Map<String, String> fields) {
        Map<String, String> selectedFields = Map.copyOf(fields);
        return submit(
                () -> {
                    EppClient active = requireClient();
                    return switch (group + ':' + operation) {
                        case "domain:check" -> {
                            var check = active.commands().domainCheck();
                            for (String name : commaSeparated(identifier)) check.name(name);
                            yield active.prepare(check.build());
                        }
                        case "domain:info" ->
                                active.prepare(
                                        active.commands()
                                                .domainInfo()
                                                .name(identifier)
                                                .hosts(
                                                        DomainInfo.Hosts.valueOf(
                                                                selectedFields.getOrDefault(
                                                                        "infoHosts", "ALL")))
                                                .authInfo(
                                                        selectedFields.getOrDefault("authInfo", ""))
                                                .build());
                        case "domain:create" ->
                                active.prepare(
                                        DomainMutationCommands.create(
                                                active.commands(), identifier, selectedFields));
                        case "domain:update" ->
                                active.prepare(
                                        DomainMutationCommands.update(
                                                active.commands(), identifier, selectedFields));
                        case "domain:status" ->
                                active.prepare(domainStatus(active, identifier, selectedFields));
                        case "domain:renew" -> {
                            LocalDate expiration;
                            try {
                                expiration =
                                        LocalDate.parse(selectedFields.get("currentExpiration"));
                            } catch (RuntimeException exception) {
                                throw new IllegalArgumentException(
                                        "Укажите текущую дату exDate в формате YYYY-MM-DD",
                                        exception);
                            }
                            int years = positiveYears(selectedFields.get("years"));
                            yield active.prepare(
                                    active.commands()
                                            .domainRenew()
                                            .name(identifier)
                                            .currentExpiration(expiration)
                                            .years(years)
                                            .build());
                        }
                        case "domain:transfer" -> {
                            TransferAction action =
                                    TransferAction.valueOf(selectedFields.get("transferAction"));
                            var transfer =
                                    active.commands()
                                            .domainTransfer()
                                            .action(action)
                                            .name(identifier)
                                            .authInfo(selectedFields.get("authInfo"))
                                            .authInfoRoid(selectedFields.get("transferAuthRoid"));
                            String period = selectedFields.get("years");
                            if (action == TransferAction.REQUEST
                                    && period != null
                                    && !period.isBlank()
                                    && !"0".equals(period)) transfer.years(positiveYears(period));
                            yield active.prepare(transfer.build());
                        }
                        case "domain:delete" ->
                                active.prepare(
                                        active.commands().domainDelete().name(identifier).build());
                        case "domain:restore" -> {
                            if (!active.greeting().extensionUris().contains(StandardExtensions.RGP))
                                throw new UnsupportedOperationException(
                                        "Сервер не объявляет расширение rgp-1.0; восстановление недоступно");
                            yield active.prepare(
                                    DomainMutationCommands.restore(
                                            active.commands(), identifier, selectedFields));
                        }
                        case "contact:check" -> {
                            var check = active.commands().contactCheck();
                            for (String id : commaSeparated(identifier)) check.id(id);
                            yield active.prepare(check.build());
                        }
                        case "contact:info" ->
                                active.prepare(
                                        active.commands()
                                                .contactInfo()
                                                .id(identifier)
                                                .authInfo(
                                                        selectedFields.getOrDefault("authInfo", ""))
                                                .build());
                        case "contact:create" ->
                                active.prepare(
                                        ContactMutationCommands.create(
                                                active.commands(), identifier, selectedFields));
                        case "contact:update" ->
                                active.prepare(
                                        ContactMutationCommands.update(
                                                active.commands(), identifier, selectedFields));
                        case "contact:status" ->
                                active.prepare(contactStatus(active, identifier, selectedFields));
                        case "contact:transfer" -> {
                            TransferAction action =
                                    TransferAction.valueOf(selectedFields.get("transferAction"));
                            yield active.prepare(
                                    active.commands()
                                            .contactTransfer()
                                            .action(action)
                                            .id(identifier)
                                            .authInfo(selectedFields.get("authInfo"))
                                            .build());
                        }
                        case "contact:delete" ->
                                active.prepare(
                                        active.commands().contactDelete().id(identifier).build());
                        case "host:check" -> {
                            var check = active.commands().hostCheck();
                            for (String name : commaSeparated(identifier)) check.name(name);
                            yield active.prepare(check.build());
                        }
                        case "host:info" ->
                                active.prepare(
                                        active.commands().hostInfo().name(identifier).build());
                        case "host:create" ->
                                active.prepare(hostCreate(active, identifier, selectedFields));
                        case "host:update" ->
                                active.prepare(hostUpdate(active, identifier, selectedFields));
                        case "host:delete" ->
                                active.prepare(
                                        active.commands().hostDelete().name(identifier).build());
                        case "poll:req" ->
                                active.prepare(active.commands().poll().request().build());
                        case "poll:ack" ->
                                active.prepare(
                                        active.commands().poll().acknowledge(identifier).build());
                        case "account:info" -> {
                            if (!(active.commands() instanceof KaznicCommandFactory kaznic))
                                throw new UnsupportedOperationException(
                                        "Этот профиль не поддерживает account:info");
                            var account = kaznic.accountInfo();
                            for (String item : commaSeparated(selectedFields.get("accountItems")))
                                account.item(AccountInfo.Item.valueOf(item));
                            yield active.prepare(account.build());
                        }
                        case "tools:sign-send" -> {
                            if (!Kaznic2026Profile.advertises(
                                    active.greeting(),
                                    Kaznic2026Profile.KZ_LAW_EXTENSION_2_ALIASES))
                                throw new UnsupportedOperationException(
                                        "Сервер не объявляет kz-law-ext 2.0; отправка подписи недоступна");
                            DigitalSignature signature =
                                    new DigitalSignature(
                                            DigitalSignature.ActionType
                                                    .REGISTRANT_IDENTITY_VERIFICATION,
                                            DigitalSignature.DocSpec
                                                    .REGISTRANT_IDENTITY_CONFIRMATION_V1,
                                            DigitalSignature.SignerRole.valueOf(
                                                    selectedFields.get("signatureSignerRole")),
                                            selectedFields.get("signatureCms"));
                            yield active.prepare(
                                    active.commands()
                                            .domainUpdate()
                                            .name(identifier)
                                            .extension(signature)
                                            .build());
                        }
                        default ->
                                throw new IllegalArgumentException(
                                        "Команда ещё не доступна в форме");
                    };
                });
    }

    private static DomainUpdate domainStatus(
            EppClient client, String name, Map<String, String> fields) {
        List<String> add = commaSeparated(fields.get("addStatus"));
        List<String> remove = commaSeparated(fields.get("removeStatus"));
        requireSeparateUnlock(add, remove);
        var builder = client.commands().domainUpdate().name(name);
        for (String code : add) builder.addStatus(code);
        for (String code : remove) builder.removeStatus(code);
        return builder.build();
    }

    private static ContactUpdate contactStatus(
            EppClient client, String id, Map<String, String> fields) {
        List<String> add = commaSeparated(fields.get("addStatus"));
        List<String> remove = commaSeparated(fields.get("removeStatus"));
        requireSeparateUnlock(add, remove);
        var builder = client.commands().contactUpdate().id(id);
        for (String code : add) builder.addStatus(code);
        for (String code : remove) builder.removeStatus(code);
        return builder.build();
    }

    private static void requireSeparateUnlock(List<String> add, List<String> remove) {
        if (remove.contains("clientUpdateProhibited") && (!add.isEmpty() || remove.size() > 1))
            throw new IllegalArgumentException(
                    "Снимите clientUpdateProhibited отдельной командой, затем изменяйте остальные статусы");
    }

    private static HostCreate hostCreate(
            EppClient client, String name, Map<String, String> fields) {
        var builder = client.commands().hostCreate().name(name);
        for (String address : commaSeparated(fields.get("hostIpv4")))
            builder.address(address, "v4");
        for (String address : commaSeparated(fields.get("hostIpv6")))
            builder.address(address, "v6");
        return builder.build();
    }

    private static HostUpdate hostUpdate(
            EppClient client, String name, Map<String, String> fields) {
        List<String> add = commaSeparated(fields.get("addStatus"));
        List<String> remove = commaSeparated(fields.get("removeStatus"));
        requireSeparateUnlock(add, remove);
        if (remove.contains("clientUpdateProhibited")
                && (!fields.getOrDefault("hostAddIpv4", "").isBlank()
                        || !fields.getOrDefault("hostAddIpv6", "").isBlank()
                        || !fields.getOrDefault("hostRemoveIpv4", "").isBlank()
                        || !fields.getOrDefault("hostRemoveIpv6", "").isBlank()
                        || !fields.getOrDefault("hostNewName", "").isBlank()))
            throw new IllegalArgumentException(
                    "Снимите clientUpdateProhibited отдельной командой перед изменением хоста");
        var builder = client.commands().hostUpdate().name(name);
        for (String address : commaSeparated(fields.get("hostAddIpv4")))
            builder.addAddress(address, "v4");
        for (String address : commaSeparated(fields.get("hostAddIpv6")))
            builder.addAddress(address, "v6");
        for (String address : commaSeparated(fields.get("hostRemoveIpv4")))
            builder.removeAddress(address, "v4");
        for (String address : commaSeparated(fields.get("hostRemoveIpv6")))
            builder.removeAddress(address, "v6");
        for (String code : add) builder.addStatus(code);
        for (String code : remove) builder.removeStatus(code);
        if (!fields.getOrDefault("hostNewName", "").isBlank())
            builder.newName(fields.get("hostNewName"));
        return builder.build();
    }

    private static List<String> commaSeparated(String value) {
        if (value == null || value.isBlank()) return List.of();
        return java.util.Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(code -> !code.isEmpty())
                .toList();
    }

    private static int positiveYears(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Укажите число лет от 1 до 99", exception);
        }
    }

    public CompletableFuture<EppWireExchange<?>> execute(
            EppPreparedRequest<?> prepared, Status expectedSession) {
        return submit(() -> executePrepared(requireClient(expectedSession), prepared));
    }

    /** Uses two read-only EPP commands to build the exact text that the registrant signs. */
    public CompletableFuture<IdentityDocumentResult> identityDocument(String name) {
        return submit(
                () -> {
                    EppClient active = requireClient();
                    EppWireExchange<DomainInfoResult> domain =
                            active.executePrepared(
                                    active.prepare(
                                            active.commands().domainInfo().name(name).build()));
                    if (!domain.reply().isSuccess() || domain.reply().data() == null)
                        throw new IllegalStateException(
                                "domain:info "
                                        + domain.reply().result().code()
                                        + " "
                                        + domain.reply().result().message());
                    EppWireExchange<ContactInfoResult> contact =
                            active.executePrepared(
                                    active.prepare(
                                            active.commands()
                                                    .contactInfo()
                                                    .id(domain.reply().data().registrant())
                                                    .build()));
                    if (!contact.reply().isSuccess() || contact.reply().data() == null)
                        throw new IllegalStateException(
                                "contact:info "
                                        + contact.reply().result().code()
                                        + " "
                                        + contact.reply().result().message());
                    return new IdentityDocumentResult(
                            RegistrantIdentityDocument.of(
                                    domain.reply().data(), contact.reply().data()),
                            domain,
                            contact);
                });
    }

    public CompletableFuture<RdapLookupResult> rdap(String type, String query, String baseUrl) {
        return submit(
                () -> {
                    requireClient();
                    RdapClient rdap =
                            new RdapClient(
                                    baseUrl == null || baseUrl.isBlank()
                                            ? null
                                            : URI.create(baseUrl.trim()),
                                    Duration.ofSeconds(15));
                    RdapClient.Response response =
                            switch (type) {
                                case "domain" -> rdap.domain(query);
                                case "nameserver" -> rdap.nameserver(query);
                                case "entity" -> rdap.entity(query);
                                case "domains" -> rdap.searchDomains(query);
                                case "help" -> rdap.help();
                                default ->
                                        throw new IllegalArgumentException("Неизвестный тип RDAP");
                            };
                    return new RdapLookupResult(response, RdapSummary.lines(response.json()));
                });
    }

    public CompletableFuture<String> helloPreview() {
        return submit(() -> requireClient().helloRequestXml());
    }

    public CompletableFuture<EppWireGreeting> hello() {
        return submit(() -> requireClient().helloWithWire());
    }

    /** Rejects a queued raw command if another window changed the shared EPP session. */
    public CompletableFuture<EppWireExchange<?>> executeXml(String xml, Status expectedSession) {
        return submit(
                () -> {
                    EppClient active = requireClient(expectedSession);
                    ManualXmlInspector.Inspection inspection = ManualXmlInspector.inspect(xml);
                    if (inspection.readOnlyObject()) {
                        EppCommand<?> responseType =
                                ReadOnlyObjectXml.responseType(active.commands(), xml);
                        return executeRaw(active, xml, responseType);
                    }
                    return active.executeRawXml(xml);
                });
    }

    public CompletableFuture<Status> logout() {
        return submit(
                () -> {
                    try {
                        if (client != null && client.state() == EppClient.State.AUTHENTICATED)
                            client.logoutWithWire();
                    } finally {
                        closeClient();
                        activeConfig = null;
                        formDefaults = Map.of();
                        status = new Status(Phase.DISCONNECTED, "Сеанс завершён", "", "", "");
                    }
                    return status;
                });
    }

    @PreDestroy
    void stop() {
        try {
            worker.submit(this::closeClient).get(2, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            closeClient();
        } finally {
            worker.shutdownNow();
        }
    }

    private EppClient requireClient() {
        if (!status().connected()) throw new IllegalStateException("Нет активного EPP-сеанса");
        return client;
    }

    private EppClient requireClient(Status expectedSession) {
        EppClient active = requireClient();
        if (expectedSession == null || status != expectedSession)
            throw new IllegalStateException(
                    "EPP-сеанс изменился до отправки команды. Проверьте аккаунт и отправьте заново.");
        return active;
    }

    private static <R> EppWireExchange<R> executePrepared(
            EppClient client, EppPreparedRequest<R> prepared) throws IOException {
        return client.executePrepared(prepared);
    }

    private static <R> EppWireExchange<R> executeRaw(
            EppClient client, String xml, EppCommand<R> responseType) throws IOException {
        return client.executeRawXml(xml, responseType);
    }

    private void closeClient() {
        EppClient old = client;
        client = null;
        if (old != null) {
            try {
                old.close();
            } catch (IOException ignored) {
                // The session is already unusable; no sensitive transport data is logged.
            }
        }
    }

    private <T> CompletableFuture<T> submit(CheckedSupplier<T> action) {
        return CompletableFuture.supplyAsync(
                () -> {
                    try {
                        T result = action.get();
                        if (client != null && client.state() == EppClient.State.CLOSED) {
                            client = null;
                            formDefaults = Map.of();
                            status =
                                    new Status(
                                            Phase.DISCONNECTED,
                                            "Сервер завершил EPP-сеанс",
                                            "",
                                            "",
                                            "");
                        }
                        return result;
                    } catch (Exception exception) {
                        if (client != null && client.state() == EppClient.State.CLOSED) {
                            client = null;
                            formDefaults = Map.of();
                            status = new Status(Phase.ERROR, safeMessage(exception), "", "", "");
                        }
                        throw new CompletionException(exception);
                    }
                },
                worker);
    }

    private static Path explicitConfig() {
        String value = System.getProperty("epp.config", "").trim();
        return value.isEmpty() ? null : Path.of(value).toAbsolutePath().normalize();
    }

    private static Path locateConfigDirectory() {
        String override = System.getProperty("epp.configDirectory", "").trim();
        if (!override.isEmpty()) return Path.of(override).toAbsolutePath().normalize();
        String packageRoot = System.getProperty("epp.packageRoot", "").trim();
        if (!packageRoot.isEmpty())
            return Path.of(packageRoot).toAbsolutePath().normalize().resolve("private-input");
        Path cwd = Path.of("").toAbsolutePath().normalize();
        Path here = cwd.resolve("private-input");
        if (Files.isDirectory(here)) return here;
        Path parent = cwd.resolve("..").resolve("private-input").normalize();
        return Files.isDirectory(parent) ? parent : here;
    }

    private static String safeMessage(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank() ? failure.getClass().getSimpleName() : message;
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
