package kz.newt.eppclient.web.session;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.kaznic.v2026.RegistrantIdentityDocument;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.rdap.RdapClient;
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
    private final DomainNsState nameserverState = new DomainNsState();
    private final Map<EppPreparedRequest<?>, DomainNsState.Guard> nsGuards =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private final EppSessionFactory factory = new EppSessionFactory();
    private final Path configDirectory = locateConfigDirectory();
    private final AccountStore accounts = new AccountStore(configDirectory);
    private final ObjectHistory objectHistory = new ObjectHistory(configDirectory);

    private record HistorySession(Status status, ObjectHistory.Scope scope) {}

    private volatile HistorySession historySession;
    private volatile Status status = idle("");
    private CompletableFuture<Status> startup = CompletableFuture.completedFuture(status);
    private volatile EppClient client;
    private volatile CheckedSupplier<ActiveAccount> activeConfig;
    private volatile Map<String, String> formDefaults = Map.of();

    private record LoginSettings(EppClientConfig client, Map<String, String> defaults) {}

    /**
     * Active connection settings with the storage that keeps the password after a password change.
     */
    private record ActiveAccount(String storage, EppClientConfig client, PasswordSink password) {}

    @FunctionalInterface
    private interface PasswordSink {
        void replace(String newPassword) throws IOException;
    }

    /** A server address typed on the login screen for this login only; null keeps the profile. */
    public record AddressOverride(String host, Integer port) {
        public static final AddressOverride NONE = new AddressOverride(null, null);

        EppClientConfig apply(EppClientConfig config) {
            return apply(config, config.login(), config.password());
        }

        EppClientConfig apply(EppClientConfig config, String login, String password) {
            boolean hostChanged = host != null && !host.isBlank();
            return config.toBuilder()
                    .host(hostChanged ? host.trim() : config.host())
                    .port(port == null ? config.port() : port)
                    .credentials(login, password)
                    .build();
        }
    }

    @PostConstruct
    void start() {
        try {
            Path explicit = explicitConfig();
            if (explicit != null && Files.isRegularFile(explicit)) {
                startup =
                        connectFiles(
                                () -> AccountStore.loadFile(explicit),
                                AddressOverride.NONE,
                                AccountStore.passwordFile(explicit).getFileName().toString(),
                                password -> AccountStore.replaceFilePassword(explicit, password));
                return;
            }
            String automatic = accounts.automatic();
            if (automatic != null) startup = connect(automatic, AddressOverride.NONE);
        } catch (IOException | RuntimeException exception) {
            status = failed("Автоматический вход: " + safeMessage(exception));
            startup = CompletableFuture.completedFuture(status);
        }
    }

    public AccountStore accounts() {
        return accounts;
    }

    public ObjectHistory objectHistory() {
        return objectHistory;
    }

    /** Captured before dispatch, so a later account switch cannot reattribute an exchange. */
    public ObjectHistory.Scope historyScope(Status expectedSession) {
        HistorySession captured = historySession;
        if (expectedSession == null
                || expectedSession != status
                || !expectedSession.connected()
                || captured == null
                || captured.status() != expectedSession)
            throw new IllegalStateException("EPP-сеанс изменился");
        return captured.scope();
    }

    public Status status() {
        Status current = status;
        if (current.phase() == Phase.AUTHENTICATED
                && (client == null || client.state() != EppClient.State.AUTHENTICATED)) {
            Status disconnected =
                    failed("Соединение с EPP закрыто. Требуется повторное подключение.");
            formDefaults = Map.of();
            status = disconnected;
            return disconnected;
        }
        return current;
    }

    public CompletableFuture<Status> startup() {
        return startup;
    }

    /** Establishes a session using the saved account, its credentials and TLS settings. */
    public CompletableFuture<Status> connect(String account, AddressOverride address) {
        return connectFiles(
                () -> accounts.load(account),
                address,
                AccountStore.DATABASE,
                password -> accounts.replacePassword(account, password));
    }

    private CompletableFuture<Status> connectFiles(
            CheckedSupplier<EppConfigFile> files,
            AddressOverride address,
            String storage,
            PasswordSink password) {
        return login(
                () -> {
                    EppConfigFile loaded = files.get();
                    return new LoginSettings(
                            address.apply(loaded.client()), formSettings(loaded.properties()));
                },
                () -> {
                    EppConfigFile loaded = files.get();
                    return new ActiveAccount(storage, address.apply(loaded.client()), password);
                });
    }

    /**
     * Logs in with the visible fields, keeping TLS and other settings from {@code base} (see {@link
     * AccountStore#baseFor}). Without it, uses KazNIC 2026, TLS and the system stores. Connection
     * parameters are not persisted by this operation.
     */
    public CompletableFuture<Status> connectTyped(
            String login, String password, Properties base, AddressOverride address) {
        return login(
                () -> {
                    Properties values =
                            AccountStore.configure(
                                    base,
                                    login,
                                    password,
                                    address.host(),
                                    address.port() == null ? 4121 : address.port());
                    return new LoginSettings(
                            EppConfigFile.parseClient(values, accounts.directory()),
                            formSettings(values));
                },
                null);
    }

    /** Connects using a snapshot of the four login fields and optional profile settings. */
    public CompletableFuture<Status> connectConfigured(
            EppClientConfig config, Properties settings) {
        Map<String, String> defaults = formSettings(settings);
        return login(() -> new LoginSettings(config, defaults), null);
    }

    private CompletableFuture<Status> login(
            CheckedSupplier<LoginSettings> settings, CheckedSupplier<ActiveAccount> source) {
        formDefaults = Map.of();
        activeConfig = null;
        status = connecting("Подключение к EPP…");
        return submit(
                () -> {
                    closeClient();
                    try {
                        LoginSettings selected = settings.get();
                        EppClientConfig config = selected.client();
                        if (config.login().isBlank() || config.password().isEmpty())
                            throw new IllegalArgumentException("Требуются логин и пароль");
                        EppClient opened = factory.open(config);
                        client = opened;
                        EppWireExchange<Void> login = opened.loginWithWire();
                        if (!login.reply().isSuccess()) {
                            closeClient();
                            status = failed(refusal(login));
                            return status;
                        }
                        activeConfig = source;
                        formDefaults = selected.defaults();
                        status = authenticated(config, opened);
                        return status;
                    } catch (Exception exception) {
                        closeClient();
                        status = failed(safeMessage(exception));
                        return status;
                    }
                });
    }

    /** Values explicitly marked as demo defaults in the demoinfo file of the active login. */
    public Map<String, String> formDefaults() {
        return status().connected() ? formDefaults : Map.of();
    }

    private static Map<String, String> formSettings(Properties properties) {
        Map<String, String> values = new java.util.HashMap<>();
        for (String key : properties.stringPropertyNames()) {
            if (key.startsWith("form.contact.") || key.startsWith("form.domain."))
                values.put(key, properties.getProperty(key, ""));
        }
        return Map.copyOf(values);
    }

    /** Redacted login XML with newPW; neither password reaches the browser. */
    public CompletableFuture<String> passwordPreview(String newPassword) {
        return submit(() -> requireClient().passwordChangePreview(newPassword));
    }

    /**
     * Changes the password through login with newPW after closing the current session, as required
     * by RFC 5730. Result code 1000 triggers persistence in the active credentials file; a rejected
     * change triggers session restoration with the previous password.
     */
    public CompletableFuture<PasswordChangeResult> changePassword(
            String newPassword, Status expectedSession) {
        return submit(
                () -> {
                    requireClient(expectedSession);
                    CheckedSupplier<ActiveAccount> active = activeConfig;
                    if (active == null)
                        throw new IllegalStateException(
                                "Смена пароля доступна после входа под сохранённой учётной"
                                        + " записью");
                    ActiveAccount loaded = active.get();
                    EppClient.validateNewPassword(newPassword, loaded.client().password());
                    try {
                        client.logoutWithWire();
                    } catch (IOException | RuntimeException ignored) {
                        // Failure to close the previous session must not prevent password-change
                        // login.
                    }
                    closeClient();
                    status = connecting("Смена пароля…");
                    EppWireExchange<Void> login;
                    try {
                        EppClient opened = factory.open(loaded.client());
                        client = opened;
                        login = opened.loginWithWire(newPassword);
                    } catch (IOException | RuntimeException exception) {
                        closeClient();
                        status = failed(safeMessage(exception));
                        throw exception;
                    }
                    String fileName = loaded.storage();
                    if (!login.reply().isSuccess()) {
                        closeClient();
                        return new PasswordChangeResult(
                                login.withRedactedRequest(),
                                false,
                                fileName,
                                "",
                                restoreSession(loaded));
                    }
                    status = authenticated(loaded.client(), client);
                    String fileError = "";
                    try {
                        loaded.password().replace(newPassword);
                    } catch (IOException | RuntimeException exception) {
                        fileError = safeMessage(exception);
                    }
                    return new PasswordChangeResult(
                            login.withRedactedRequest(), true, fileName, fileError, "");
                });
    }

    /** Logs in again with the unchanged password after the registry refused newPW. */
    private String restoreSession(ActiveAccount loaded) {
        try {
            EppClient opened = factory.open(loaded.client());
            client = opened;
            EppWireExchange<Void> login = opened.loginWithWire();
            if (login.reply().isSuccess()) {
                status = authenticated(loaded.client(), opened);
                return "Сеанс восстановлен с прежним паролем.";
            }
            closeClient();
            String message = refusal(login);
            status = failed(message);
            return "Вход с прежним паролем не выполнен: " + message;
        } catch (IOException | RuntimeException exception) {
            closeClient();
            status = failed(safeMessage(exception));
            return "Не удалось восстановить сеанс: " + safeMessage(exception);
        }
    }

    public CompletableFuture<EppPreparedRequest<?>> prepare(
            String group, String operation, String identifier, Map<String, String> fields) {
        Map<String, String> selectedFields = Map.copyOf(fields);
        return submit(
                () -> {
                    EppClient active = requireClient();
                    EppPreparedRequest<?> prepared =
                            FormCommandFactory.prepare(
                                    active, group, operation, identifier, selectedFields);
                    if (kaznic(active)
                            && prepared.command()
                                    instanceof kz.newt.eppclient.command.DomainUpdate update
                            && DomainNsState.changes(update))
                        nsGuards.put(prepared, nameserverState.guard(active, update));
                    return prepared;
                });
    }

    public CompletableFuture<EppWireExchange<?>> execute(
            EppPreparedRequest<?> prepared, Status expectedSession) {
        return submit(
                () -> {
                    EppClient active = requireClient(expectedSession);
                    var command = prepared.command();
                    if (kaznic(active)
                            && command instanceof kz.newt.eppclient.command.DomainUpdate update
                            && DomainNsState.changes(update))
                        nameserverState.requireCurrent(active, nsGuards.remove(prepared));
                    try {
                        EppWireExchange<?> exchange = executePrepared(active, prepared);
                        rememberNameservers(active, command, exchange);
                        return exchange;
                    } finally {
                        invalidateNameservers(command);
                    }
                });
    }

    /** Returns a local warning when the resulting NS set is empty; performs no network I/O. */
    public String delegationWarning(EppPreparedRequest<?> prepared) {
        var command = prepared.command();
        boolean zero =
                command instanceof kz.newt.eppclient.command.DomainCreate create
                        && create.nameservers().isEmpty()
                        && create.hostAttributes().isEmpty();
        DomainNsState.Guard guard = nsGuards.get(prepared);
        zero |= guard != null && guard.result().isEmpty();
        return zero
                ? "Предупреждение: итоговый набор NS пуст. Допустимость этого сценария требует уточнения KazNIC."
                : "";
    }

    /** Explicit read-only operation; previewing an NS update never sends this command. */
    public CompletableFuture<EppWireExchange<?>> loadNameservers(
            String name, Status expectedSession) {
        return submit(
                () -> {
                    EppClient active = requireClient(expectedSession);
                    var info =
                            active.commands()
                                    .domainInfo()
                                    .name(name)
                                    .hosts(kz.newt.eppclient.command.DomainInfo.Hosts.ALL)
                                    .build();
                    EppWireExchange<?> exchange = active.executePrepared(active.prepare(info));
                    rememberNameservers(active, info, exchange);
                    return exchange;
                });
    }

    private static boolean kaznic(EppClient active) {
        return active.commands() instanceof kz.newt.eppclient.kaznic.v2026.KaznicCommandFactory;
    }

    private void rememberNameservers(
            EppClient active, EppCommand<?> command, EppWireExchange<?> exchange) {
        if (kaznic(active)
                && command instanceof kz.newt.eppclient.command.DomainInfo info
                && exchange.reply().isSuccess()
                && exchange.reply().data()
                        instanceof kz.newt.eppclient.response.DomainInfoResult result)
            nameserverState.record(active, info, result);
    }

    private void invalidateNameservers(EppCommand<?> command) {
        String name =
                switch (command) {
                    case kz.newt.eppclient.command.DomainCreate value -> value.name();
                    case kz.newt.eppclient.command.DomainUpdate value -> value.name();
                    case kz.newt.eppclient.command.DomainDelete value -> value.name();
                    case kz.newt.eppclient.command.DomainRenew value -> value.name();
                    case kz.newt.eppclient.command.DomainTransfer value -> value.name();
                    default -> null;
                };
        if (name != null) nameserverState.invalidate(name);
        if (command instanceof kz.newt.eppclient.command.HostUpdate
                || command instanceof kz.newt.eppclient.command.HostDelete) nameserverState.clear();
    }

    /** Uses two read-only EPP commands to build the exact text that the registrant signs. */
    public CompletableFuture<IdentityDocumentResult> identityDocument(String name) {
        return submit(() -> RegistryLookups.identityDocument(requireClient(), name));
    }

    /** Executes the authenticated workbench's public HTTPS RDAP operation. */
    public CompletableFuture<RdapLookupResult> rdap(String type, String query, String baseUrl) {
        return submit(
                () -> {
                    requireClient();
                    return RegistryLookups.rdap(type, query, baseUrl);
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
                        EppWireExchange<?> exchange = executeRaw(active, xml, responseType);
                        rememberNameservers(active, responseType, exchange);
                        return exchange;
                    }
                    if (kaznic(active))
                        nameserverState.validateXml(
                                active, active.commands(), inspection.action(), xml);
                    if (inspection.action().startsWith("domain:")
                            || inspection.action().startsWith("host:")) {
                        nameserverState.clear();
                        nsGuards.clear();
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
                        status = idle("Сеанс завершён");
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
                    "EPP-сеанс изменился до отправки команды. Требуется проверка учётной записи"
                            + " и повторная отправка команды.");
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
        nameserverState.clear();
        nsGuards.clear();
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
                            nameserverState.clear();
                            nsGuards.clear();
                            formDefaults = Map.of();
                            status = idle("Сервер завершил EPP-сеанс");
                        }
                        return result;
                    } catch (Exception exception) {
                        if (client != null && client.state() == EppClient.State.CLOSED) {
                            client = null;
                            nameserverState.clear();
                            nsGuards.clear();
                            formDefaults = Map.of();
                            status = failed(safeMessage(exception));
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

    private Status authenticated(EppClientConfig config, EppClient opened) {
        Status authenticated =
                new Status(
                        Phase.AUTHENTICATED,
                        "Подключено",
                        config.login(),
                        config.host(),
                        opened.profileVersion());
        historySession =
                new HistorySession(
                        authenticated,
                        new ObjectHistory.Scope(
                                config.host(),
                                config.port(),
                                opened.profileVersion(),
                                config.login()));
        return authenticated;
    }

    private static Status connecting(String message) {
        return new Status(Phase.CONNECTING, message, "", "", "");
    }

    private static Status idle(String message) {
        return new Status(Phase.DISCONNECTED, message, "", "", "");
    }

    private static Status failed(String message) {
        return new Status(Phase.ERROR, message, "", "", "");
    }

    /** "code message" of a refused login. */
    private static String refusal(EppWireExchange<Void> login) {
        return login.reply().result().code() + " " + login.reply().result().message();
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
