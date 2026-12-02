package kz.newt.eppclient.web.session;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import kz.newt.eppclient.EppClient;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.EppConfigFile;
import kz.newt.eppclient.EppMessageQueue;
import kz.newt.eppclient.EppPreparedRequest;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.EppSessionFactory;
import kz.newt.eppclient.EppWireDecodeException;
import kz.newt.eppclient.EppWireExchange;
import kz.newt.eppclient.EppWireGreeting;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.Poll;
import kz.newt.eppclient.command.RgpRestore;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kz.v2026.AccountInfo;
import kz.newt.eppclient.kz.v2026.AccountInfoResult;
import kz.newt.eppclient.kz.v2026.KzCommandFactory;
import kz.newt.eppclient.kz.v2026.RegistrantIdentityDocument;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.response.PollResult;
import kz.newt.eppclient.xml.EppWire;
import kz.newt.eppclient.xml.SecureXml;
import kz.newt.rdap.RdapClient;
import org.springframework.stereotype.Service;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Owns the one active, blocking EPP session on a dedicated worker thread. Background work runs on
 * the same thread, so it never overlaps a command: hello keeps an idle session open, an optional
 * automatic poll reads, stores and acknowledges registry messages, and account:info keeps the
 * balance current. When the server has closed an idle session, the next command logs in again once
 * with the saved account before it is sent; a command is never resent after a failure.
 */
@Service
public final class EppConnectionService {
    /** Hello after this much idleness; {@code -Depp.keepAliveSeconds=0} turns keep-alive off. */
    private static final long KEEP_ALIVE_NANOS =
            TimeUnit.SECONDS.toNanos(Long.getLong("epp.keepAliveSeconds", 240));

    /**
     * A command after a longer pause (the keep-alive was missed, e.g. while the computer slept)
     * first checks the session with hello.
     */
    private static final long PROBE_NANOS = KEEP_ALIVE_NANOS + TimeUnit.SECONDS.toNanos(60);

    private static final long TICK_SECONDS = 30;

    /** Pause between the steps of a poll round, so that queued commands run in between. */
    private static final long POLL_PAUSE_MILLIS = 1000;

    /** Messages read in one poll round at most; the rest wait for the next round. */
    private static final int POLL_ROUND_LIMIT = 100;

    /**
     * Header figures of the current session; nulls mean not known yet.
     *
     * @param session session the figures belong to
     * @param queueCount messages in the registry queue by the last reply that reported it
     * @param account last account:info data; its raw values are shown, no formula is applied
     * @param accountAt when it was received
     * @param settings automatic poll and balance warning of the account
     * @param lastPollAt end of the last poll round
     * @param pollNote why the last round stopped early; empty when it completed
     */
    public record Indicators(
            Status session,
            Integer queueCount,
            AccountInfoResult account,
            Instant accountAt,
            AccountStore.SessionSettings settings,
            Instant lastPollAt,
            String pollNote) {
        static Indicators none(Status session, AccountStore.SessionSettings settings) {
            return new Indicators(session, null, null, null, settings, null, "");
        }

        /** The raw balance is below the threshold set for the account. */
        public boolean lowBalance() {
            BigDecimal threshold = settings.balanceThreshold();
            return account != null
                    && account.balance() != null
                    && threshold != null
                    && account.balance().compareTo(threshold) < 0;
        }

        Indicators withQueue(Integer count) {
            return new Indicators(
                    session, count, account, accountAt, settings, lastPollAt, pollNote);
        }

        Indicators withAccount(AccountInfoResult value, Instant at) {
            return new Indicators(session, queueCount, value, at, settings, lastPollAt, pollNote);
        }

        Indicators withSettings(AccountStore.SessionSettings value) {
            return new Indicators(
                    session, queueCount, account, accountAt, value, lastPollAt, pollNote);
        }

        Indicators withPoll(Instant at, String note) {
            return new Indicators(session, queueCount, account, accountAt, settings, at, note);
        }
    }

    /**
     * Sent to every open window from the worker thread.
     *
     * @param indicators current figures
     * @param notice text for a notification; empty when only the figures changed
     * @param warning the notice reports a problem
     */
    public record Update(Indicators indicators, String notice, boolean warning) {}

    /** Outcome of one poll req (and its ack) in a round. */
    private record PollStep(boolean added, boolean more, String note) {}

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

    /** Wakes the worker for keep-alive and automatic poll; never talks to the server itself. */
    private final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(
                    task -> {
                        Thread thread = new Thread(task, "epp-timer");
                        thread.setDaemon(true);
                        return thread;
                    });

    private final DomainNsState nameserverState = new DomainNsState();
    private final Map<EppPreparedRequest<?>, DomainNsState.Guard> nsGuards =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** Client each request was prepared on; one prepared before a new login is prepared again. */
    private final Map<EppPreparedRequest<?>, EppClient> preparedOwners =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private final EppSessionFactory factory = new EppSessionFactory();
    private final Path configDirectory = locateConfigDirectory();
    private final AccountStore accounts = new AccountStore(configDirectory);
    private final ObjectHistory objectHistory = new ObjectHistory(configDirectory);
    private final PollMessages pollMessages = new PollMessages(configDirectory);
    private final List<Consumer<Update>> listeners = new CopyOnWriteArrayList<>();

    private record HistorySession(Status status, ObjectHistory.Scope scope) {}

    private volatile HistorySession historySession;
    private volatile Status status = idle("");
    private CompletableFuture<Status> startup = CompletableFuture.completedFuture(status);
    private volatile EppClient client;
    private volatile CheckedSupplier<ActiveAccount> activeConfig;
    private volatile Map<String, String> formDefaults = Map.of();

    /** Saved account of the session, or null for typed credentials or a profile file. */
    private volatile String activeLogin;

    private volatile AccountStore.SessionSettings sessionSettings =
            AccountStore.SessionSettings.OFF;
    private volatile Indicators indicators = Indicators.none(status, sessionSettings);
    private volatile boolean lowBalanceWarned;

    /** {@link System#nanoTime()} of the last exchange with the server. */
    private volatile long lastExchange = System.nanoTime();

    /** When the next automatic poll round is due, in {@link System#nanoTime()}. */
    private volatile long nextPollAt;

    /** Set on the worker while a closed session is re-established; the session stays shown. */
    private volatile boolean resuming;

    private final AtomicBoolean keepAliveQueued = new AtomicBoolean();
    private volatile CompletableFuture<Integer> pollRound = CompletableFuture.completedFuture(0);
    private Status pollSession;

    private record LoginSettings(
            EppClientConfig client,
            Map<String, String> defaults,
            AccountStore.SessionSettings session) {}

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
        timer.scheduleWithFixedDelay(this::tick, TICK_SECONDS, TICK_SECONDS, TimeUnit.SECONDS);
        try {
            Path explicit = explicitConfig();
            if (explicit != null && Files.isRegularFile(explicit)) {
                startup =
                        connectFiles(
                                () -> AccountStore.loadFile(explicit),
                                AddressOverride.NONE,
                                AccountStore.passwordFile(explicit).getFileName().toString(),
                                password -> AccountStore.replaceFilePassword(explicit, password),
                                null);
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

    public PollMessages pollMessages() {
        return pollMessages;
    }

    /** Saved account of the current session; null when not connected under a saved account. */
    public String activeAccount() {
        return status().connected() ? activeLogin : null;
    }

    /** Figures of the current session; {@link Indicators#session()} tells whose they are. */
    public Indicators indicators() {
        return indicators;
    }

    /**
     * Receives every {@link Update} on the worker thread; the listener must hand it to its UI with
     * {@code UI.access} and never block. Returns the action that unsubscribes.
     */
    public Runnable subscribe(Consumer<Update> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /**
     * Rereads the automatic poll and balance settings of the active saved account after they were
     * changed; a poll switched on starts its first round now.
     */
    public void reloadSessionSettings() {
        String login = activeLogin;
        Status session = status;
        if (login == null || !session.connected()) return;
        AccountStore.SessionSettings settings;
        try {
            settings = accounts.sessionSettings(login);
        } catch (IOException | RuntimeException exception) {
            return;
        }
        if (status != session || !java.util.Objects.equals(login, activeLogin)) return;
        boolean started = settings.polling() && !sessionSettings.polling();
        sessionSettings = settings;
        lowBalanceWarned = false;
        Indicators updated = updateIndicators(value -> value.withSettings(settings));
        if (settings.polling())
            nextPollAt =
                    started
                            ? System.nanoTime()
                            : Math.min(
                                    nextPollAt,
                                    System.nanoTime()
                                            + TimeUnit.MINUTES.toNanos(settings.pollMinutes()));
        publish(lowBalanceNotice(updated), updated.lowBalance());
        if (started) startPoll(session);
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
        // A session being re-established on the worker keeps its status until that finishes.
        if (resuming) return current;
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
                password -> accounts.replacePassword(account, password),
                account);
    }

    /** {@code account} names the saved account whose settings may change later, else null. */
    private CompletableFuture<Status> connectFiles(
            CheckedSupplier<EppConfigFile> files,
            AddressOverride address,
            String storage,
            PasswordSink password,
            String account) {
        return login(
                () -> {
                    EppConfigFile loaded = files.get();
                    return new LoginSettings(
                            address.apply(loaded.client()),
                            formSettings(loaded.properties()),
                            AccountStore.SessionSettings.of(loaded.properties()));
                },
                () -> {
                    EppConfigFile loaded = files.get();
                    return new ActiveAccount(storage, address.apply(loaded.client()), password);
                },
                account);
    }

    /**
     * Logs in with the visible fields, keeping TLS and other settings from {@code base} (see {@link
     * AccountStore#baseFor}). Without it, uses the KZ 2026 profile, TLS and the system stores.
     * Connection parameters are not persisted by this operation.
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
                            formSettings(values),
                            AccountStore.SessionSettings.of(values));
                },
                null,
                null);
    }

    /** Connects using a snapshot of the four login fields and optional profile settings. */
    public CompletableFuture<Status> connectConfigured(
            EppClientConfig config, Properties settings) {
        Map<String, String> defaults = formSettings(settings);
        AccountStore.SessionSettings session = AccountStore.SessionSettings.of(settings);
        return login(() -> new LoginSettings(config, defaults, session), null, null);
    }

    /**
     * Without {@code source} (typed credentials) a session closed by the server cannot be
     * re-established; {@code account} is the saved account whose settings apply, or null.
     */
    private CompletableFuture<Status> login(
            CheckedSupplier<LoginSettings> settings,
            CheckedSupplier<ActiveAccount> source,
            String account) {
        formDefaults = Map.of();
        activeConfig = null;
        activeLogin = null;
        sessionSettings = AccountStore.SessionSettings.OFF;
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
                        activeLogin = account;
                        formDefaults = selected.defaults();
                        sessionSettings = selected.session();
                        lowBalanceWarned = false;
                        status = authenticated(config, opened);
                        touch();
                        observeQueue(login.reply(), false);
                        afterLogin(status);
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
                    if (kzProfile(active)
                            && prepared.command()
                                    instanceof kz.newt.eppclient.command.DomainUpdate update
                            && DomainNsState.changes(update))
                        nsGuards.put(prepared, nameserverState.guard(active, update));
                    preparedOwners.put(prepared, active);
                    return prepared;
                });
    }

    /**
     * Sends a prepared request once. A session that the server closed while idle is re-established
     * first; the request is then prepared again on the new session (same command, new clTRID). An
     * NS change prepared on the old session is refused, since its snapshot belongs to that session.
     */
    public CompletableFuture<EppWireExchange<?>> execute(
            EppPreparedRequest<?> prepared, Status expectedSession) {
        return submit(
                () -> {
                    EppClient active = liveClient(expectedSession);
                    var command = prepared.command();
                    if (kzProfile(active)
                            && command instanceof kz.newt.eppclient.command.DomainUpdate update
                            && DomainNsState.changes(update))
                        nameserverState.requireCurrent(active, nsGuards.remove(prepared));
                    EppPreparedRequest<?> sendable =
                            preparedOwners.remove(prepared) == active
                                    ? prepared
                                    : active.prepare(command);
                    try {
                        EppWireExchange<?> exchange = executePrepared(active, sendable);
                        touch();
                        rememberNameservers(active, command, exchange);
                        afterExchange(command, exchange);
                        return exchange;
                    } catch (EppWireDecodeException failure) {
                        touch();
                        afterUndecoded(failure);
                        throw failure;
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
                ? "Предупреждение: итоговый набор NS пуст. Допустимость этого сценария требует уточнения реестра."
                : "";
    }

    /** Explicit read-only operation; previewing an NS update never sends this command. */
    public CompletableFuture<EppWireExchange<?>> loadNameservers(
            String name, Status expectedSession) {
        return submit(
                () -> {
                    EppClient active = liveClient(expectedSession);
                    var info =
                            active.commands()
                                    .domainInfo()
                                    .name(name)
                                    .hosts(kz.newt.eppclient.command.DomainInfo.Hosts.ALL)
                                    .build();
                    EppWireExchange<?> exchange = active.executePrepared(active.prepare(info));
                    touch();
                    observeQueue(exchange.reply(), false);
                    rememberNameservers(active, info, exchange);
                    return exchange;
                });
    }

    private static boolean kzProfile(EppClient active) {
        return active.commands() instanceof kz.newt.eppclient.kz.v2026.KzCommandFactory;
    }

    private void rememberNameservers(
            EppClient active, EppCommand<?> command, EppWireExchange<?> exchange) {
        if (kzProfile(active)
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
        return submit(
                () -> {
                    IdentityDocumentResult result =
                            RegistryLookups.identityDocument(
                                    live(requireClient(), PROBE_NANOS), name);
                    touch();
                    return result;
                });
    }

    /**
     * RDAP service the workbench lookup will use: the typed address, the .KZ RDAP for .kz and .қаз
     * names, or null for the IANA bootstrap.
     */
    public static java.net.URI rdapServiceBase(String type, String query, String baseUrl) {
        return RegistryLookups.serviceBase(type, query, baseUrl);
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
        return submit(
                () -> {
                    EppWireGreeting greeting = live(requireClient(), PROBE_NANOS).helloWithWire();
                    touch();
                    return greeting;
                });
    }

    /** Rejects a queued raw command if another window changed the shared EPP session. */
    public CompletableFuture<EppWireExchange<?>> executeXml(String xml, Status expectedSession) {
        return submit(
                () -> {
                    EppClient active = liveClient(expectedSession);
                    ManualXmlInspector.Inspection inspection = ManualXmlInspector.inspect(xml);
                    if (inspection.readOnlyObject()) {
                        EppCommand<?> responseType =
                                ReadOnlyObjectXml.responseType(active.commands(), xml);
                        EppWireExchange<?> exchange = executeRaw(active, xml, responseType);
                        touch();
                        observeQueue(exchange.reply(), false);
                        rememberNameservers(active, responseType, exchange);
                        return exchange;
                    }
                    if (kzProfile(active))
                        nameserverState.validateXml(
                                active, active.commands(), inspection.action(), xml);
                    if (inspection.action().startsWith("domain:")
                            || inspection.action().startsWith("host:")) {
                        nameserverState.clear();
                        nsGuards.clear();
                    }
                    try {
                        EppWireExchange<Void> exchange = active.executeRawXml(xml);
                        touch();
                        afterRawExchange(inspection.action(), xml, exchange);
                        return exchange;
                    } catch (EppWireDecodeException failure) {
                        touch();
                        afterUndecoded(failure);
                        throw failure;
                    }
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
                        activeLogin = null;
                        formDefaults = Map.of();
                        status = idle("Сеанс завершён");
                    }
                    return status;
                });
    }

    @PreDestroy
    void stop() {
        timer.shutdownNow();
        try {
            worker.submit(this::closeClient).get(2, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            closeClient();
        } finally {
            worker.shutdownNow();
        }
    }

    // ---------- keep-alive, reconnect, automatic poll and balance ----------

    /** Runs on the timer thread: queues keep-alive or a poll round on the worker, if one is due. */
    private void tick() {
        try {
            Status session = status;
            if (!session.connected() || resuming || client == null) return;
            long now = System.nanoTime();
            if (sessionSettings.polling() && now - nextPollAt >= 0 && pollRound.isDone()) {
                startPoll(session);
                return;
            }
            if (KEEP_ALIVE_NANOS > 0
                    && now - lastExchange >= KEEP_ALIVE_NANOS
                    && keepAliveQueued.compareAndSet(false, true))
                background(
                        () -> {
                            keepAliveQueued.set(false);
                            EppClient active = client;
                            if (status != session
                                    || active == null
                                    || active.state() != EppClient.State.AUTHENTICATED) return;
                            live(active, KEEP_ALIVE_NANOS);
                        });
        } catch (RuntimeException ignored) {
            // A failed tick must not cancel the schedule; the next tick tries again.
        }
    }

    /**
     * Returns a client that has answered recently: after {@code idleNanos} without an exchange it
     * sends hello, and when the server has closed the session it logs in again once. Runs on the
     * worker; a session that only failed to decode the greeting stays as it is.
     */
    private EppClient live(EppClient active, long idleNanos) {
        if (KEEP_ALIVE_NANOS <= 0 || System.nanoTime() - lastExchange < idleNanos) return active;
        try {
            active.helloWithWire();
            touch();
            return active;
        } catch (IOException failure) {
            if (active.state() != EppClient.State.CLOSED) {
                touch();
                return active;
            }
            return resume(failure);
        }
    }

    /**
     * Logs in again with the saved account after the server closed the session. The session keeps
     * its {@link Status} when the login, server and profile are the same, so prepared requests and
     * windows stay valid. Never used for a password change. Throws {@link IllegalStateException}:
     * the command that triggered it has not been sent.
     */
    private EppClient resume(IOException failure) {
        CheckedSupplier<ActiveAccount> source = activeConfig;
        Status session = status;
        if (source == null || !session.connected())
            throw new SessionLost(
                    "Сервер закрыл EPP-сеанс. Команда не отправлена; требуется повторный вход.",
                    failure);
        resuming = true;
        try {
            closeClient();
            ActiveAccount loaded = source.get();
            EppClientConfig config = loaded.client();
            EppClient opened = factory.open(config);
            client = opened;
            EppWireExchange<Void> login = opened.loginWithWire();
            if (!login.reply().isSuccess())
                throw new IOException("вход отклонён: " + refusal(login));
            if (!session.login().equals(config.login())
                    || !session.host().equals(config.host())
                    || historySession == null
                    || historySession.scope().port() != config.port()
                    || !session.profile().equals(opened.profileVersion()))
                status = authenticated(config, opened);
            touch();
            observeQueue(login.reply(), false);
            publish(
                    "Сервер закрыл неактивный EPP-сеанс; выполнен повторный вход под "
                            + config.login()
                            + ".",
                    false);
            return opened;
        } catch (Exception exception) {
            closeClient();
            activeConfig = null;
            activeLogin = null;
            formDefaults = Map.of();
            status =
                    failed(
                            "Сервер закрыл EPP-сеанс; повторный вход не выполнен: "
                                    + safeMessage(exception));
            publish(status.message(), true);
            throw new SessionLost(status.message() + ". Команда не отправлена.", failure);
        } finally {
            resuming = false;
        }
    }

    private void touch() {
        lastExchange = System.nanoTime();
    }

    /** Queues background work on the worker; failures become a notice to the windows. */
    private void background(CheckedRunnable task) {
        submit(
                        () -> {
                            task.run();
                            return null;
                        })
                .whenComplete(
                        (ignored, error) -> {
                            if (error != null) publish(backgroundFailure(error), true);
                        });
    }

    private static String backgroundFailure(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null)
            cause = cause.getCause();
        return "Фоновый запрос к EPP-серверу: " + safeMessage(cause);
    }

    /** After a login: balance at once, the first poll round when automatic poll is on. */
    private void afterLogin(Status session) {
        queueAccountRefresh(session);
        if (sessionSettings.polling()) {
            nextPollAt = System.nanoTime();
            startPoll(session);
        }
    }

    /**
     * Reads, stores and acknowledges queued messages on the worker until 1300; returns the number
     * of new messages, or the running round when one is already in progress.
     */
    public CompletableFuture<Integer> pollNow() {
        return pollNow(status());
    }

    /** Collects only for the session displayed by the requesting window. */
    public CompletableFuture<Integer> pollNow(Status session) {
        if (session != status() || !session.connected())
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Нет активного EPP-сеанса"));
        return startPoll(session);
    }

    private synchronized CompletableFuture<Integer> startPoll(Status session) {
        if (pollSession == session && !pollRound.isDone()) return pollRound;
        CompletableFuture<Integer> round = new CompletableFuture<>();
        pollRound = round;
        pollSession = session;
        pollStep(session, round, 0, 0);
        return round;
    }

    /** One step per worker task, with a pause, so that the user's commands run in between. */
    private void pollStep(Status session, CompletableFuture<Integer> round, int step, int added) {
        submit(() -> pollOnce(session))
                .whenComplete(
                        (outcome, error) -> {
                            if (error != null) {
                                finishPoll(
                                        session,
                                        round,
                                        added,
                                        "Автоматический poll прерван: " + backgroundFailure(error));
                                return;
                            }
                            int total = added + (outcome.added() ? 1 : 0);
                            if (!outcome.more() || step + 1 >= POLL_ROUND_LIMIT) {
                                finishPoll(session, round, total, outcome.note());
                                return;
                            }
                            try {
                                timer.schedule(
                                        () -> pollStep(session, round, step + 1, total),
                                        POLL_PAUSE_MILLIS,
                                        TimeUnit.MILLISECONDS);
                            } catch (RuntimeException rejected) {
                                round.complete(total);
                            }
                        });
    }

    /** poll req, then the message is stored and only then acknowledged with poll ack. */
    private PollStep pollOnce(Status session) throws IOException {
        EppClient active = client;
        if (status != session || active == null || active.state() != EppClient.State.AUTHENTICATED)
            return new PollStep(false, false, "");
        active = live(active, PROBE_NANOS);
        ObjectHistory.Scope scope = historyScope(session);
        PollMessages.Received message;
        try {
            EppWireExchange<PollResult> request =
                    active.executePrepared(
                            active.prepare(active.commands().poll().request().build()));
            touch();
            observeQueue(request.reply(), true);
            int code = request.reply().result().code();
            if (code == 1300) return new PollStep(false, false, "");
            if (!request.reply().isSuccess())
                return new PollStep(
                        false,
                        false,
                        "poll req: " + code + " " + request.reply().result().message());
            message = PollMessageText.received(request, Instant.now());
        } catch (EppWireDecodeException failure) {
            touch();
            message = PollMessageText.received(failure, Instant.now());
            if (message == null) throw failure;
        }
        if (message == null) return new PollStep(false, false, "poll req: ответ без msgID");
        // Without a local copy the message would be lost after ack.
        boolean added = pollMessages.store(scope, message);
        EppWireExchange<PollResult> ack =
                active.executePrepared(
                        active.prepare(
                                active.commands().poll().acknowledge(message.messageId()).build()));
        touch();
        observeQueue(ack.reply(), true);
        if (!ack.reply().isSuccess())
            return new PollStep(
                    added,
                    false,
                    "poll ack "
                            + message.messageId()
                            + ": "
                            + ack.reply().result().code()
                            + " "
                            + ack.reply().result().message());
        markAcknowledged(scope, message.messageId());
        return new PollStep(added, true, "");
    }

    private void finishPoll(
            Status session, CompletableFuture<Integer> round, int added, String note) {
        if (status == session) {
            long interval = TimeUnit.MINUTES.toNanos(Math.max(1, sessionSettings.pollMinutes()));
            nextPollAt = System.nanoTime() + interval;
            updateIndicators(value -> value.withPoll(Instant.now(), note));
            String notice =
                    added > 0
                            ? "Получено сообщений реестра: "
                                    + added
                                    + ". Они сохранены в «Сообщения реестра»."
                            : note;
            publish(notice, !note.isEmpty());
            if (session.connected()) queueAccountRefresh(session);
        }
        round.complete(added);
    }

    private void queueAccountRefresh(Status session) {
        background(() -> refreshAccount(session));
    }

    /** account:info for the header; only the KZ profile has it. */
    private void refreshAccount(Status session) throws IOException {
        EppClient active = client;
        if (status != session
                || active == null
                || active.state() != EppClient.State.AUTHENTICATED
                || !(active.commands() instanceof KzCommandFactory)) return;
        active = live(active, PROBE_NANOS);
        if (!(active.commands() instanceof KzCommandFactory kzCommands)) return;
        EppWireExchange<AccountInfoResult> exchange =
                active.executePrepared(
                        active.prepare(
                                kzCommands
                                        .accountInfo()
                                        .item(AccountInfo.Item.BALANCE)
                                        .item(AccountInfo.Item.CREDIT_LIMIT)
                                        .item(AccountInfo.Item.LOCKED_AMOUNT)
                                        .build()));
        touch();
        observeQueue(exchange.reply(), false);
        if (exchange.reply().isSuccess() && exchange.reply().data() != null)
            accountReceived(exchange.reply().data());
    }

    private void accountReceived(AccountInfoResult account) {
        Indicators updated = updateIndicators(value -> value.withAccount(account, Instant.now()));
        boolean low = updated.lowBalance();
        String notice = low && !lowBalanceWarned ? lowBalanceNotice(updated) : "";
        lowBalanceWarned = low;
        publish(notice, low);
    }

    private static String lowBalanceNotice(Indicators value) {
        if (!value.lowBalance()) return "";
        return "Баланс "
                + value.account().balance().toPlainString()
                + " ниже порога "
                + value.settings().balanceThreshold().toPlainString()
                + ", заданного для учётной записи.";
    }

    /**
     * Records the reply's msgQ count. A poll reply with 1300 means an empty queue; other replies
     * without msgQ say nothing about it.
     */
    private void observeQueue(EppReply<?> reply, boolean poll) {
        EppMessageQueue queue = reply.messageQueue();
        Integer count;
        if (queue != null) count = Math.max(queue.count(), queue.hasMessages() ? 1 : 0);
        else if (poll && reply.result().code() == 1300) count = 0;
        else return;
        Integer known = indicators.session() == status ? indicators.queueCount() : null;
        if (count.equals(known)) return;
        updateIndicators(value -> value.withQueue(count));
        publish("", false);
    }

    /** Stores a manually read message and records a manual ack; refreshes the balance. */
    private void afterExchange(EppCommand<?> command, EppWireExchange<?> exchange) {
        boolean poll = command instanceof Poll;
        observeQueue(exchange.reply(), poll);
        if (command instanceof Poll value) {
            if (!value.acknowledge()) storeManual(exchange);
            else if (exchange.reply().isSuccess()) markAcknowledged(value.messageId());
        }
        if (exchange.reply().isSuccess()
                && exchange.reply().data() instanceof AccountInfoResult account)
            accountReceived(account);
        if (exchange.reply().isSuccess() && paid(command)) queueAccountRefresh(status);
    }

    private void afterRawExchange(String action, String xml, EppWireExchange<Void> exchange) {
        String[] poll = rawPoll(xml);
        observeQueue(exchange.reply(), poll != null);
        if (poll != null) {
            if ("req".equals(poll[0])) storeManual(exchange);
            else if ("ack".equals(poll[0]) && exchange.reply().isSuccess())
                markAcknowledged(poll[1]);
        }
        // Hand-written XML is not decoded further: any successful domain change may be paid.
        if (exchange.reply().isSuccess()
                && List.of("domain:create", "domain:renew", "domain:transfer", "domain:update")
                        .contains(action)) queueAccountRefresh(status);
    }

    private void afterUndecoded(EppWireDecodeException failure) {
        EppMessageQueue queue = failure.messageQueue();
        if (queue == null) return;
        int count = Math.max(queue.count(), queue.hasMessages() ? 1 : 0);
        updateIndicators(value -> value.withQueue(count));
        publish("", false);
    }

    /** A message read with poll req from the form is kept as well; its ack stays manual. */
    private void storeManual(EppWireExchange<?> exchange) {
        PollMessages.Received message = PollMessageText.received(exchange, Instant.now());
        if (message == null) return;
        try {
            pollMessages.store(historyScope(status), message);
        } catch (IOException | RuntimeException exception) {
            publish(
                    "Сообщение реестра "
                            + message.messageId()
                            + " не сохранено локально: "
                            + safeMessage(exception)
                            + ". До ack требуется сохранить его из журнала.",
                    true);
        }
    }

    private void markAcknowledged(String messageId) {
        try {
            markAcknowledged(historyScope(status), messageId);
        } catch (RuntimeException ignored) {
            // The session changed; the stored message only keeps its pending mark.
        }
    }

    private void markAcknowledged(ObjectHistory.Scope scope, String messageId) {
        try {
            pollMessages.acknowledged(scope, messageId, Instant.now());
        } catch (IOException | RuntimeException ignored) {
            // The ack reached the server; only the local mark is missing.
        }
    }

    /** {op, msgID} of hand-written poll XML, or null for another command. */
    private static String[] rawPoll(String xml) {
        try {
            Element root = SecureXml.parse(xml).getDocumentElement();
            for (Node command = root.getFirstChild();
                    command != null;
                    command = command.getNextSibling())
                if (command instanceof Element element
                        && EppWire.EPP.equals(element.getNamespaceURI())
                        && "command".equals(element.getLocalName()))
                    for (Node node = element.getFirstChild();
                            node != null;
                            node = node.getNextSibling())
                        if (node instanceof Element poll
                                && EppWire.EPP.equals(poll.getNamespaceURI())
                                && "poll".equals(poll.getLocalName()))
                            return new String[] {
                                poll.getAttribute("op"), poll.getAttribute("msgID")
                            };
        } catch (RuntimeException ignored) {
            // Already sent and answered; an unreadable request only skips the bookkeeping.
        }
        return null;
    }

    /** Operations the registry charges for: create, renew, restore request, transfer request. */
    private static boolean paid(EppCommand<?> command) {
        return switch (command) {
            case kz.newt.eppclient.command.DomainCreate ignored -> true;
            case kz.newt.eppclient.command.DomainRenew ignored -> true;
            case kz.newt.eppclient.command.DomainTransfer transfer ->
                    transfer.action() == TransferAction.REQUEST;
            case kz.newt.eppclient.command.DomainUpdate update ->
                    update.extensions().stream()
                            .anyMatch(
                                    extension ->
                                            extension instanceof RgpRestore restore
                                                    && restore.operation()
                                                            == RgpRestore.Operation.REQUEST);
            default -> false;
        };
    }

    private synchronized Indicators updateIndicators(UnaryOperator<Indicators> change) {
        Indicators current = indicators;
        Status session = status;
        if (current.session() != session) current = Indicators.none(session, sessionSettings);
        indicators = change.apply(current);
        return indicators;
    }

    private void publish(String notice, boolean warning) {
        Indicators current = indicators;
        if (current.session() != status) current = Indicators.none(status, sessionSettings);
        Update update = new Update(current, notice == null ? "" : notice, warning);
        for (Consumer<Update> listener : listeners) {
            try {
                listener.accept(update);
            } catch (RuntimeException ignored) {
                // A closed window must not stop the others from being told.
            }
        }
    }

    @FunctionalInterface
    private interface CheckedRunnable {
        void run() throws Exception;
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

    /** The session of {@code expectedSession}, re-established first if the server closed it. */
    private EppClient liveClient(Status expectedSession) {
        EppClient active = live(requireClient(expectedSession), PROBE_NANOS);
        // A new login under other server data replaces the session; nothing is sent then.
        requireClient(expectedSession);
        return active;
    }

    /**
     * The server closed the session and it could not be re-established; the windows were already
     * told, and the command that found it was not sent.
     */
    private static final class SessionLost extends IllegalStateException {
        SessionLost(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static Throwable unwrap(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null)
            cause = cause.getCause();
        return cause;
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
