package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.AttachmentType;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import kz.newt.eppclient.EppMessageQueue;
import kz.newt.eppclient.EppPreparedRequest;
import kz.newt.eppclient.EppWireDecodeException;
import kz.newt.eppclient.EppWireExchange;
import kz.newt.eppclient.EppWireGreeting;
import kz.newt.eppclient.kaznic.v2026.DetachedSignature;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.response.HostInfoResult;
import kz.newt.eppclient.response.PollResult;
import kz.newt.eppclient.web.session.CadesTimestamp;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.ManualXmlInspector;
import kz.newt.eppclient.web.session.ObjectHistory;
import kz.newt.eppclient.web.session.ReplySummary;
import kz.newt.eppclient.web.session.SessionHandles;
import kz.newt.eppclient.xml.RawResponseXml;

/**
 * Coordinates command forms, XML previews and the exchange journal for an authenticated session.
 * Each prepared request is submitted once; its reply updates the journal and navigation status. The
 * journal outlives a lost session and is cleared on logout or when another account logs in.
 */
final class Workbench extends SplitLayout {
    private static final List<String> OBJECT_GROUPS = List.of("domain", "contact", "host");

    /** TSA requests block for up to ~40 s; they run off the UI thread and the EPP worker. */
    private static final Executor TIMESTAMPS =
            Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("tsa-", 0).factory());

    private final EppConnectionService connections;
    private final Runnable onStatusChange;
    private final NavigationPanel navigation;
    private final Consumer<String> openGroup;
    private final CommandForm form;
    private final XmlView xml;

    private EppPreparedRequest<?> prepared;
    private EppConnectionService.Status preparedSession;
    private long previewRevision;
    private boolean busy;
    private final SessionHandles handles = new SessionHandles();

    /** Lower-case {@code login@host} whose exchanges the journal holds; null when empty. */
    private String journalOwner;

    /** Last reply or failure of a session that has ended, for the login screen. */
    private String sessionEndNote = "";

    /**
     * What a request was submitted as. Its reply is attributed to this, not to the form, which
     * stays editable while the request runs.
     */
    private record Sent(String command, String identifier, String group, boolean mutating) {
        String title() {
            return identifier.isBlank() ? command : command + " · " + identifier;
        }
    }

    /**
     * {@code openGroup} switches the command group through the shell's navigation; {@code
     * onStatusChange} notifies the shell when a reply ends or replaces the session.
     */
    Workbench(
            EppConnectionService connections,
            NavigationPanel navigation,
            Consumer<String> openGroup,
            Runnable onStatusChange) {
        this.connections = connections;
        this.navigation = navigation;
        this.openGroup = openGroup;
        this.onStatusChange = onStatusChange;
        setSizeFull();
        setMinHeight("0");
        // Local style setup avoids callbacks before child components are initialized.
        getStyle()
                .set("--vaadin-split-layout-splitter-size", "1px")
                .set("--vaadin-split-layout-splitter-target-size", "9px")
                .set(
                        "--vaadin-split-layout-splitter-background",
                        "var(--vaadin-border-color-secondary)")
                .set("--vaadin-split-layout-handle-background", "var(--vaadin-border-color)");
        form =
                new CommandForm(
                        this::requestPreview,
                        this::sendForm,
                        this::requestPreview,
                        () -> connections.status().connected());

        form.onLoadNameservers(this::loadNameservers);
        form.onNcaLayerSign(this::ncaLayerSign);
        form.onLoadStatuses(this::loadStatuses);
        xml = new XmlView(this::sendXml, this::reuseParameter, this::openHistory);

        // Left column: the form above the manual XML; the right column is the journal only.
        SplitLayout formAndXml = Ui.hairline(new SplitLayout(form, xml));
        formAndXml.setOrientation(SplitLayout.Orientation.VERTICAL);
        formAndXml.setSizeFull();
        formAndXml.setMinHeight("0");
        // The form is the main tool: long create/update forms got ~185 px at 58 % in 1440×900.
        formAndXml.setSplitterPosition(68);
        VerticalLayout work = new VerticalLayout(formAndXml);
        work.setSizeFull();
        work.setMinHeight("0");
        work.setMinWidth("22rem");
        work.setPadding(false);
        work.setSpacing(false);
        xml.onExpandedChange(
                expanded -> {
                    work.removeAll();
                    if (expanded) {
                        formAndXml.addToPrimary(form);
                        formAndXml.addToSecondary(xml);
                        // Panel flex values must be restored after resizing the split layout.
                        formAndXml.setSplitterPosition(formAndXml.getSplitterPosition());
                        work.add(formAndXml);
                    } else {
                        // Without a splitter the form takes all space above the XML header;
                        // the split's inline sizes would otherwise keep the old proportions.
                        form.getStyle().remove("flex");
                        xml.getStyle().remove("flex");
                        work.add(form, xml);
                        work.expand(form);
                    }
                });

        addToPrimary(work);
        addToSecondary(xml.journal());
        setSplitterPosition(62);
    }

    void selectGroup(String group) {
        form.selectGroup(group);
        requestPreview();
        form.focusIdentifier();
    }

    /**
     * Applies a journal parameter to the form, switching the command group when required. An exDate
     * opens domain:renew; a ROID is only copied, since it is never an object name.
     */
    private void reuseParameter(ExchangeLog.Parameter parameter) {
        String label = parameter.label();
        if (label.endsWith("roid")) return;
        if (label.endsWith("exDate")) {
            renewFrom(parameter);
            return;
        }
        String group = groupOf(label, form.group());
        if (!group.equals(form.group()) && NavigationPanel.GROUPS.contains(group))
            openGroup.accept(group);
        form.setIdentifier(parameter.value());
    }

    /** Opens domain:renew with the domain of the entry and its current expiration date. */
    private void renewFrom(ExchangeLog.Parameter parameter) {
        String date = expirationDate(parameter.value());
        if (date.isEmpty()) {
            form.error("Дата exDate не распознана: " + parameter.value());
            return;
        }
        int colon = parameter.label().indexOf(':');
        String prefix = colon < 0 ? "" : parameter.label().substring(0, colon + 1);
        String name = parameter.related().getOrDefault(prefix + "name", "");
        if (!"domain".equals(form.group())) openGroup.accept("domain");
        form.openOperation("renew");
        if (!name.isBlank()) form.setIdentifier(name);
        form.setCurrentExpiration(date);
    }

    /**
     * exDate is a dateTime such as {@code 2027-01-01T00:00:00.0Z}; renew takes its date in UTC as
     * YYYY-MM-DD. Returns an empty string when the value is not a date.
     */
    static String expirationDate(String value) {
        String text = value == null ? "" : value.strip();
        try {
            return OffsetDateTime.parse(text)
                    .withOffsetSameInstant(ZoneOffset.UTC)
                    .toLocalDate()
                    .toString();
        } catch (DateTimeParseException ignored) {
            // Not a full dateTime; a plain date or a date prefix is accepted below.
        }
        try {
            return LocalDate.parse(text.length() > 10 ? text.substring(0, 10) : text).toString();
        } catch (DateTimeParseException ignored) {
            return "";
        }
    }

    /** Infers the command group from a parameter name, e.g. {@code domain:name → domain}. */
    private static String groupOf(String label, String current) {
        if (label.startsWith("domain:")) return "domain";
        if (label.startsWith("contact:")) return "contact";
        if (label.startsWith("host:")) return "host";
        if (label.startsWith("poll:") || "epp:poll".equals(label) || "message id".equals(label))
            return "poll";
        return current;
    }

    void sessionConnected() {
        EppConnectionService.Status state = connections.status();
        String owner = (state.login() + "@" + state.host()).toLowerCase(Locale.ROOT);
        // The journal belongs to one account; another login starts a new one.
        if (journalOwner != null && !journalOwner.equals(owner)) clearJournal();
        journalOwner = owner;
        xml.log().owner(state.login());
        sessionEndNote = "";
        form.setDefaults(connections.formDefaults());
        selectGroup(form.group());
    }

    /**
     * Resets requests and form inputs when the session is lost or a login starts. The journal,
     * session suggestions and navigation marks are kept for the same account.
     */
    void suspend() {
        ++previewRevision;
        forgetPrepared();
        busy = false;
        form.setDefaults(Map.of());
        form.clear();
        xml.setRequest("", false);
        syncXml();
    }

    /** Clears requests, replies, the journal and form inputs: logout and application exit. */
    void clear() {
        suspend();
        clearJournal();
        journalOwner = null;
        sessionEndNote = "";
    }

    private void clearJournal() {
        handles.clear();
        form.suggest(handles);
        xml.log().clear();
        navigation.clearMarks();
    }

    /** Last reply code and message of the session that has ended; empty otherwise. */
    String sessionEndNote() {
        return sessionEndNote;
    }

    /** Number of exchanges that logout or exit would discard. */
    int journalSize() {
        return xml.log().size();
    }

    /** Link that downloads the journal as a ZIP, for the logout and exit confirmations. */
    Anchor journalDownload() {
        Anchor download =
                new Anchor(
                        xml.log().exportHandler(),
                        AttachmentType.DOWNLOAD,
                        "Выгрузить журнал обмена (ZIP)");
        download.addClassName("epp-journal-download");
        return download;
    }

    /** Remembers why the session ended when the reply has left it closed. */
    private void noteIfSessionEnded(String text) {
        if (!connections.status().connected()) sessionEndNote = text;
    }

    // ---------- preview ----------

    private void loadNameservers() {
        if (busy || form.identifier().isBlank()) return;
        EppConnectionService.Status expected = connections.status();
        Sent sent = new Sent("domain:info", form.identifier(), "domain", false);
        forgetPrepared();
        run(
                connections.loadNameservers(sent.identifier(), expected),
                sent,
                exchange -> {
                    if (connections.status() != expected) return;
                    showExchange("domain:info · текущие NS", sent, exchange, "");
                    requestPreview();
                },
                null);
    }

    /** Reads the object's statuses with info and narrows the add and remove lists to them. */
    private void loadStatuses() {
        if (busy) return;
        String id = form.identifier();
        if (id.isBlank()) {
            form.error("Требуется идентификатор объекта для загрузки статусов");
            return;
        }
        EppConnectionService.Status expected = connections.status();
        if (!expected.connected()) {
            form.error("Нет активного EPP-сеанса. Требуется повторное подключение.");
            onStatusChange.run();
            return;
        }
        String group = form.group();
        Sent sent = new Sent(group + ":info", id, group, false);
        String title = sent.title() + " · текущие статусы";
        forgetPrepared();
        formReady(false);
        xml.log().request(title, "", "");
        xml.log().waiting("Получение текущих статусов…");
        run(
                connections
                        .prepare(group, "info", id, Map.of())
                        .thenCompose(request -> connections.execute(request, expected)),
                sent,
                exchange -> {
                    showExchange(title, sent, exchange, "");
                    Object data = exchange.reply().data();
                    List<String> statuses =
                            data instanceof DomainInfoResult info
                                    ? info.statuses()
                                    : data instanceof ContactInfoResult info
                                            ? info.statuses()
                                            : data instanceof HostInfoResult info
                                                    ? info.statuses()
                                                    : null;
                    if (statuses != null
                            && connections.status() == expected
                            && form.group().equals(group)) form.setCurrentStatuses(id, statuses);
                    requestPreview();
                },
                null);
    }

    private void requestPreview() {
        long revision = ++previewRevision;
        forgetPrepared();
        formReady(false);
        xml.setXmlCommand(form.xmlCommand());
        xml.setRequest("", false);
        form.note("");
        form.refreshIdentifierVisibility();
        String command = form.command();
        if ("tools:translit".equals(command)) {
            form.showTransliteration();
            return;
        }
        EppConnectionService.Status previewSession = connections.status();
        if (!previewSession.connected()) return;
        String missing = form.missingInput();
        if (!missing.isEmpty()) {
            form.note(missing);
            return;
        }
        if ("session:hello".equals(command) || "session:passwd".equals(command)) {
            whenPreviewed(
                    "session:hello".equals(command)
                            ? connections.helloPreview()
                            : connections.passwordPreview(form.newPassword()),
                    revision,
                    previewSession,
                    value -> {
                        xml.setRequest(value, false);
                        formReady(true);
                    });
            return;
        }
        if ("tools:sign-doc".equals(command)) {
            formReady(true);
            return;
        }
        if ("tools:rdap".equals(command)) {
            xml.setRequest(form.rdapPreview(), false);
            formReady(true);
            return;
        }
        whenPreviewed(
                connections.prepare(
                        form.group(), form.operation(), form.identifier(), form.fields()),
                revision,
                previewSession,
                value -> {
                    prepared = value;
                    preparedSession = previewSession;
                    xml.setRequest(value.xml(), false);
                    form.note(connections.delegationWarning(value));
                    formReady(!busy);
                });
    }

    /** Displays a preview only while its form revision and EPP session remain current. */
    private <T> void whenPreviewed(
            CompletableFuture<T> preview,
            long revision,
            EppConnectionService.Status previewSession,
            Consumer<T> onReady) {
        UI ui = UI.getCurrent();
        preview.whenComplete(
                (value, error) ->
                        ui.access(
                                () -> {
                                    if (revision != previewRevision) return;
                                    if (previewSession != connections.status()) {
                                        form.error(
                                                "EPP-сеанс изменился. Требуется повторное формирование запроса.");
                                        return;
                                    }
                                    if (error != null) {
                                        form.error("Ошибка: " + message(unwrap(error)));
                                        return;
                                    }
                                    onReady.accept(value);
                                }));
    }

    private void formReady(boolean ready) {
        form.setSendEnabled(
                ready
                        || (!busy
                                && "account:info".equals(form.command())
                                && connections.status().connected()));
        syncXml();
    }

    private void syncXml() {
        xml.setState(busy, form.sendEnabled());
    }

    // ---------- sending ----------

    private void sendXml() {
        String text = xml.text();
        if (busy || text.isBlank()) return;
        if (xml.unchanged()) {
            if (!xml.sent()) sendForm();
            return;
        }
        sendManual(text);
    }

    private void sendForm() {
        if (busy) return;
        String command = form.command();
        switch (command) {
            case "session:hello" -> hello();
            case "tools:sign-doc" -> identityDocument();
            case "tools:rdap" -> rdap();
            case "session:passwd" -> confirmPasswordChange();
            case "account:info" -> {
                if (prepared == null || preparedSession == null) prepareAndSendAccountInfo();
                else sendPrepared(command);
            }
            default -> sendPrepared(command);
        }
    }

    /** The form's command as submitted now; replies and failures are attributed to it. */
    private Sent current() {
        return new Sent(
                form.command(),
                form.identifier(),
                form.group(),
                CommandCatalog.needsConfirmation(form.command(), form.transferAction()));
    }

    private void prepareAndSendAccountInfo() {
        EppConnectionService.Status selectedSession = connections.status();
        if (!selectedSession.connected()) {
            form.error("Нет активного EPP-сеанса. Требуется повторное подключение.");
            onStatusChange.run();
            return;
        }
        long revision = ++previewRevision;
        busy = true;
        form.setSendEnabled(false);
        syncXml();
        UI ui = UI.getCurrent();
        connections
                .prepare("account", "info", "", form.fields())
                .whenComplete(
                        (value, error) ->
                                ui.access(
                                        () -> {
                                            busy = false;
                                            if (revision != previewRevision
                                                    || !"account:info".equals(form.command())) {
                                                requestPreview();
                                                return;
                                            }
                                            if (selectedSession != connections.status()) {
                                                form.error(
                                                        "EPP-сеанс изменился. Требуется повторное"
                                                                + " формирование запроса.");
                                                formReady(false);
                                                return;
                                            }
                                            if (error != null) {
                                                form.error("Ошибка: " + message(unwrap(error)));
                                                formReady(false);
                                                return;
                                            }
                                            prepared = value;
                                            preparedSession = selectedSession;
                                            xml.setRequest(value.xml(), false);
                                            submit(value, selectedSession, current(), null);
                                        }));
    }

    private void sendPrepared(String command) {
        EppPreparedRequest<?> selected = prepared;
        EppConnectionService.Status selectedSession = preparedSession;
        if (selected == null || selectedSession == null) {
            form.error("Запрос не подготовлен. Требуется корректное заполнение полей формы.");
            return;
        }
        if (selectedSession != connections.status()) {
            sessionChanged();
            return;
        }
        if (!CommandCatalog.needsConfirmation(command, form.transferAction())) {
            submit(selected, selectedSession, current(), null);
            return;
        }
        boolean destructive = CommandCatalog.destructive(command);
        String identifier = form.identifier();
        confirm(
                "Подтверждение отправки: "
                        + command
                        + (identifier.isBlank() ? "" : " · " + identifier),
                CommandCatalog.confirmationText(command),
                destructive ? "Удалить" : "Отправить команду",
                destructive,
                () -> {
                    if (prepared == selected && preparedSession == selectedSession)
                        submit(selected, selectedSession, current(), null);
                },
                "Сервер: " + connections.status().host(),
                identifier.isBlank() ? "" : "Объект: " + identifier);
    }

    /**
     * Sends a prepared request and records it in the journal and the object history. A request that
     * did not come from the form passes {@code afterReply}, which restores the form's own preview
     * once the reply or failure is shown.
     */
    private void submit(
            EppPreparedRequest<?> selected,
            EppConnectionService.Status selectedSession,
            Sent sent,
            Runnable afterReply) {
        if (connections.status() != selectedSession) {
            sessionChanged();
            return;
        }
        ObjectHistory.Scope scope = captureHistoryScope(selectedSession);
        if (scope == null) return;
        String title = sent.title();
        forgetPrepared();
        formReady(false);
        // The status explains why submission remains disabled until a new request is prepared.
        if (afterReply == null)
            form.note(
                    "Запрос отправлен. Ответ отображается в журнале. Повторная отправка требует"
                            + " изменения полей или действия «Новый запрос».");
        xml.setRequest(selected.xml(), true);
        xml.log().request(title, selected.xml(), "XML запроса");
        xml.log().waiting("Ожидание ответа сервера…");
        run(
                recordHistory(connections.execute(selected, selectedSession), scope),
                sent,
                result -> showExchange(title, sent, result.exchange(), result.warning()),
                afterReply);
    }

    private void forgetPrepared() {
        prepared = null;
        preparedSession = null;
    }

    /** The prepared request belongs to a session that has ended or been replaced. */
    private void sessionChanged() {
        forgetPrepared();
        formReady(false);
        form.error("EPP-сеанс изменился. Требуется повторное формирование запроса.");
        onStatusChange.run();
    }

    // ---------- poll ack and info from the journal ----------

    /** Adds «Подтвердить (ack)» for a message read with poll req. */
    private void offerAck(VerticalLayout body, String messageId) {
        Button ack = new Button("Подтвердить (ack)", VaadinIcon.CHECK.create());
        ack.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.SMALL);
        ack.setTooltipText("Отправить poll ack для сообщения " + messageId);
        ack.addClickListener(event -> confirmAck(messageId, ack));
        ExchangeLog.action(body, ack);
    }

    /** Sends poll ack for {@code messageId} after the usual confirmation of poll:ack. */
    private void confirmAck(String messageId, Button ack) {
        if (busy) {
            form.error("Требуется дождаться ответа на текущий запрос.");
            return;
        }
        EppConnectionService.Status session = connections.status();
        if (!session.connected()) {
            form.error("Нет активного EPP-сеанса. Требуется повторное подключение.");
            onStatusChange.run();
            return;
        }
        confirm(
                "Подтверждение отправки: poll:ack · " + messageId,
                CommandCatalog.confirmationText("poll:ack"),
                "Подтвердить (ack)",
                false,
                () -> {
                    if (busy) return;
                    if (connections.status() != session) {
                        sessionChanged();
                        return;
                    }
                    ack.setEnabled(false);
                    Sent sent = new Sent("poll:ack", messageId, "poll", true);
                    ++previewRevision;
                    forgetPrepared();
                    busy = true;
                    formReady(false);
                    UI ui = UI.getCurrent();
                    connections
                            .prepare("poll", "ack", messageId, Map.of())
                            .whenComplete(
                                    (value, error) ->
                                            ui.access(
                                                    () -> {
                                                        busy = false;
                                                        if (error != null
                                                                || connections.status()
                                                                        != session) {
                                                            ack.setEnabled(true);
                                                            if (error != null)
                                                                form.error(
                                                                        "Ошибка: "
                                                                                + message(
                                                                                        unwrap(
                                                                                                error)));
                                                            else sessionChanged();
                                                            requestPreview();
                                                            return;
                                                        }
                                                        submit(
                                                                value,
                                                                session,
                                                                sent,
                                                                this::requestPreview);
                                                    }));
                },
                "Сервер: " + session.host(),
                "Сообщение: " + messageId);
    }

    /** Opens info for the object of a command whose outcome on the server is unknown. */
    private Button infoButton(Sent sent) {
        Button check =
                new Button(
                        "Проверить через " + sent.group() + ":info",
                        VaadinIcon.SEARCH.create(),
                        event -> {
                            if (busy) return;
                            if (!sent.group().equals(form.group())) openGroup.accept(sent.group());
                            form.openOperation("info");
                            form.setIdentifier(sent.identifier());
                        });
        check.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.SMALL);
        return check;
    }

    private void hello() {
        String request = xml.text();
        Sent sent = current();
        ++previewRevision;
        prepared = null;
        formReady(false);
        xml.setRequest(request, true);
        xml.log().request("session:hello", request, "XML запроса");
        xml.log().waiting("Ожидание приветствия сервера…");
        run(connections.hello(), sent, exchange -> showGreeting(exchange, sent), null);
    }

    private void showGreeting(EppWireGreeting exchange, Sent sent) {
        xml.setRequest(exchange.requestXml(), true);
        xml.log()
                .reply(
                        "Приветствие сервера",
                        "greeting",
                        ReplySummary.greeting(exchange),
                        exchange.responseXml(),
                        "XML ответа");
        navigation.mark(sent.group(), "✓");
        formReady(true);
    }

    private void confirmPasswordChange() {
        String password = form.newPassword();
        if (!form.missingInput().isEmpty()) return;
        EppConnectionService.Status state = connections.status();
        confirm(
                "Подтверждение смены пароля: " + state.login(),
                "Текущий сеанс завершается; подключение к "
                        + state.host()
                        + " устанавливается с новым паролем. После успешного ответа пароль сохраняется в локальном файле учётных данных.",
                "Сменить пароль",
                false,
                () -> {
                    if (connections.status() != state) {
                        form.error(
                                "EPP-сеанс изменился. Требуется повторная подготовка смены пароля.");
                        onStatusChange.run();
                        return;
                    }
                    submitPasswordChange(password, state);
                });
    }

    private void submitPasswordChange(
            String password, EppConnectionService.Status selectedSession) {
        Sent sent = current();
        ++previewRevision;
        formReady(false);
        form.clearPasswords();
        xml.log().request("session:passwd", xml.text(), "XML запроса (пароли скрыты)");
        xml.log().waiting("Смена пароля…");
        run(
                connections.changePassword(password, selectedSession),
                sent,
                result -> {
                    xml.setRequest(result.exchange().requestXml(), true);
                    StringBuilder text = new StringBuilder(ReplySummary.of(result.exchange()));
                    if (!result.changed()) {
                        text.append("\nПароль не изменён.");
                        if (!result.sessionNote().isBlank())
                            text.append('\n').append(result.sessionNote());
                    } else if (result.fileError().isBlank()) {
                        text.append("\nПароль изменён на сервере и записан в ")
                                .append(result.accountFile())
                                .append('.');
                    } else {
                        text.append("\nПредупреждение: пароль на сервере изменён, но файл ")
                                .append(result.accountFile())
                                .append(" не обновлён (")
                                .append(result.fileError())
                                .append(
                                        "). Для следующего входа требуется ручное обновление пароля в ")
                                .append(result.accountFile())
                                .append(".");
                    }
                    String code = ReplySummary.code(result.exchange());
                    xml.log()
                            .reply(
                                    "session:passwd",
                                    code,
                                    text.toString(),
                                    result.exchange().responseXml(),
                                    "XML ответа");
                    navigation.mark(sent.group(), code);
                    noteIfSessionEnded(
                            "Смена пароля: "
                                    + code
                                    + " "
                                    + result.exchange().reply().result().message()
                                    + (result.sessionNote().isBlank()
                                            ? ""
                                            : "\n" + result.sessionNote()));
                    onStatusChange.run();
                },
                null);
    }

    private void identityDocument() {
        String name = form.identifier();
        long revision = previewRevision;
        formReady(false);
        xml.log().request("tools:sign-doc · " + name, "", "");
        xml.log().waiting("Получение сведений о домене и контакте регистранта…");
        run(
                connections.identityDocument(name),
                current(),
                result -> {
                    String requests =
                            pair(
                                    result.domainInfo().requestXml(),
                                    result.contactInfo().requestXml());
                    String responses =
                            pair(
                                    result.domainInfo().responseXml(),
                                    result.contactInfo().responseXml());
                    byte[] bytes = result.document().bytes();
                    VerticalLayout bubble =
                            xml.log()
                                    .reply(
                                            "Документ для подписи",
                                            "doc",
                                            "Создан из данных реестра.\nSHA-256: "
                                                    + DetachedSignature.sha256Hex(bytes)
                                                    + "\n\n"
                                                    + result.document().text(),
                                            requests,
                                            "XML запросов",
                                            responses,
                                            "XML ответов");
                    bubble.addComponentAtIndex(
                            1, new Div(download(result.document().domainName(), bytes)));
                    if (revision == previewRevision && "tools:sign-doc".equals(form.command())) {
                        xml.setRequest(requests, true);
                        formReady(true);
                    }
                },
                null);
    }

    /**
     * Signs the identity document of the form's domain in NCALayer: the document is rebuilt from
     * registry data, shown for confirmation, signed by the registrant in NCALayer as a detached
     * CMS, then stamped here with the GOST 2015 timestamp the registry requires. The result fills
     * the sign-send form; sending stays a separate, confirmed step.
     */
    private void ncaLayerSign() {
        EppConnectionService.Status session = connections.status();
        if (!session.connected()) {
            form.error("Нет активного EPP-сеанса. Требуется повторное подключение.");
            onStatusChange.run();
            return;
        }
        String name = form.identifier();
        if (name.isBlank()) {
            form.error("Требуется имя домена.");
            return;
        }
        SignatureForm signature = form.signature();
        long version = signature.beginExternal("Получение документа из данных реестра…");
        UI ui = UI.getCurrent();
        connections
                .identityDocument(name)
                .whenComplete(
                        (result, error) ->
                                ui.access(
                                        () -> {
                                            if (error != null)
                                                signature.failExternal(
                                                        version,
                                                        "Документ не получен: "
                                                                + message(unwrap(error)));
                                            else if (connections.status() != session)
                                                signature.failExternal(
                                                        version,
                                                        "EPP-сеанс изменился. Требуется повторить подписание.");
                                            else
                                                confirmNcaLayer(
                                                        signature, version, session, result);
                                        }));
    }

    private void confirmNcaLayer(
            SignatureForm signature,
            long version,
            EppConnectionService.Status session,
            EppConnectionService.IdentityDocumentResult result) {
        byte[] document = result.document().bytes();
        URI tsa = CadesTimestamp.serviceFor(session.host());
        TextArea text = new TextArea("Документ для подписи регистранта");
        text.setValue(result.document().text());
        text.setReadOnly(true);
        text.setWidthFull();
        text.setMaxHeight("20rem");
        text.addClassName("epp-identity-document");
        VerticalLayout content =
                new VerticalLayout(
                        text,
                        Ui.secondary(
                                new Span(
                                        "SHA-256 документа: "
                                                + DetachedSignature.sha256Hex(document))),
                        new Span(
                                "Регистрант выбирает свой ключ НУЦ РК и вводит пароль в окне NCALayer. "
                                        + "Клиент получает только подпись и добавляет метку времени ГОСТ 2015 от "
                                        + tsa.getHost()
                                        + "."));
        content.setPadding(false);
        signature.progress(version, "Документ получен; требуется подтверждение подписания.");
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Подписание в NCALayer: " + result.document().domainName());
        dialog.setText(content);
        dialog.setWidth("min(48rem, 95vw)");
        dialog.setCancelable(true);
        dialog.setCancelText("Отмена");
        dialog.setConfirmText("Подписать в NCALayer");
        dialog.addCancelListener(event -> signature.failExternal(version, "Подписание отменено."));
        dialog.addConfirmListener(
                event -> signInNcaLayer(signature, version, session, document, tsa));
        dialog.open();
    }

    private void signInNcaLayer(
            SignatureForm signature,
            long version,
            EppConnectionService.Status session,
            byte[] document,
            URI tsa) {
        UI ui = UI.getCurrent();
        signature.progress(
                version, "Ожидание NCALayer: выбор ключа и ввод пароля в окне NCALayer…");
        signature
                .signInNcaLayer(document, CadesTimestamp.testCertificates(session.host()))
                .thenApplyAsync(
                        cms -> {
                            ui.access(
                                    () ->
                                            signature.progress(
                                                    version,
                                                    "Получение метки времени ГОСТ 2015 от "
                                                            + tsa.getHost()
                                                            + "…"));
                            try {
                                return CadesTimestamp.apply(cms, tsa);
                            } catch (IOException exception) {
                                throw new CompletionException(
                                        new IOException(
                                                "Метка времени не получена: " + message(exception),
                                                exception));
                            }
                        },
                        TIMESTAMPS)
                .whenComplete(
                        (stamped, error) ->
                                ui.access(
                                        () -> {
                                            if (error != null)
                                                signature.failExternal(
                                                        version, message(unwrap(error)));
                                            else
                                                signature.acceptExternal(
                                                        version,
                                                        stamped.base64Cms(),
                                                        describe(stamped));
                                        }));
    }

    /** One line about a stamped NCALayer signature for the sign-send form. */
    private static String describe(CadesTimestamp.Result stamped) {
        DateTimeFormatter time =
                DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
        StringBuilder text = new StringBuilder("CMS из NCALayer");
        if (!stamped.signer().isBlank()) text.append(" · ").append(stamped.signer());
        if (!stamped.identity().isBlank()) text.append(" (").append(stamped.identity()).append(')');
        if (stamped.notAfter() != null)
            text.append(" · сертификат до ")
                    .append(
                            DateTimeFormatter.ofPattern("dd.MM.yyyy")
                                    .withZone(ZoneId.systemDefault())
                                    .format(stamped.notAfter()));
        return text.append(" · метка времени ГОСТ 2015 ")
                .append(time.format(stamped.timestamp()))
                .toString();
    }

    /** Combines domain:info and contact:info XML associated with an identity document. */
    private static String pair(String domainInfo, String contactInfo) {
        return "domain:info\n" + domainInfo + "\n\ncontact:info\n" + contactInfo;
    }

    private static Anchor download(String domainName, byte[] bytes) {
        String fileName =
                domainName.replaceAll("[^A-Za-z0-9.-]", "_")
                        + "-identity-"
                        + UUID.randomUUID().toString().substring(0, 8)
                        + ".txt";
        return new Anchor(
                DownloadHandler.fromInputStream(
                        event ->
                                new DownloadResponse(
                                        new ByteArrayInputStream(bytes),
                                        fileName,
                                        "text/plain; charset=utf-8",
                                        bytes.length)),
                "Скачать документ для подписи");
    }

    private void rdap() {
        long revision = previewRevision;
        String type = form.rdapType();
        String query = form.identifier();
        formReady(false);
        xml.log().request("RDAP " + type + (query.isBlank() ? "" : " · " + query), "", "");
        xml.log().waiting("Ожидание HTTPS RDAP-ответа…");
        run(
                connections.rdap(type, query, form.rdapBaseUrl()),
                current(),
                result -> {
                    xml.log()
                            .reply(
                                    "GET " + result.response().uri(),
                                    "HTTP " + result.response().status(),
                                    String.join("\n", result.summary()),
                                    "GET " + result.response().uri(),
                                    "HTTPS-запрос",
                                    result.response().body(),
                                    "JSON-ответ");
                    if (revision == previewRevision && "tools:rdap".equals(form.command())) {
                        xml.setRequest("GET " + result.response().uri(), true);
                        formReady(true);
                    }
                },
                null);
    }

    private void sendManual(String draft) {
        ManualXmlInspector.Inspection inspection;
        try {
            inspection = ManualXmlInspector.inspect(draft);
        } catch (IllegalArgumentException exception) {
            xml.error(exception.getMessage());
            return;
        }
        if (inspection.readOnlyObject()) {
            submitManual(draft, inspection);
            return;
        }
        EppConnectionService.Status confirmedSession = connections.status();
        boolean destructive = CommandCatalog.destructive(inspection.action());
        confirm(
                "Подтверждение отправки: " + inspection.action(),
                destructive
                        ? "XML передаётся без изменений. "
                                + CommandCatalog.confirmationText(inspection.action())
                        : "XML передаётся без изменений. Запрос может изменять данные реестра.",
                "Отправить XML",
                destructive,
                () -> {
                    if (!draft.equals(xml.text()) || confirmedSession != connections.status()) {
                        xml.error(
                                "XML-запрос или EPP-сеанс изменился. Требуется повторная проверка и подтверждение отправки.");
                        return;
                    }
                    submitManual(draft, inspection);
                },
                "Сервер: " + confirmedSession.host());
    }

    private void submitManual(String draft, ManualXmlInspector.Inspection inspection) {
        EppConnectionService.Status selectedSession = connections.status();
        if (!selectedSession.connected()) {
            xml.error("Нет активного EPP-сеанса. Требуется повторное подключение.");
            onStatusChange.run();
            return;
        }
        ObjectHistory.Scope scope = captureHistoryScope(selectedSession);
        if (scope == null) return;
        String action = inspection.action();
        // The object of hand-written XML is not known here; only its reply data is harvested.
        Sent sent =
                new Sent(action, "", groupOf(action, form.group()), !inspection.readOnlyObject());
        String title = "XML · " + action;
        ++previewRevision;
        forgetPrepared();
        formReady(false);
        xml.setRequest(draft, true);
        xml.log().request(title, draft, "XML запроса");
        xml.log().waiting("Ожидание ответа сервера…");
        run(
                recordHistory(connections.executeXml(draft, selectedSession), scope),
                sent,
                result -> showExchange(title, sent, result.exchange(), result.warning()),
                null);
    }

    private void openHistory() {
        EppConnectionService.Status current = connections.status();
        if (!current.connected()) {
            xml.error("Просмотр истории требует активного EPP-сеанса.");
            onStatusChange.run();
            return;
        }
        ObjectHistory.Scope scope = captureHistoryScope(current);
        if (scope == null) return;
        new ObjectHistoryDialog(connections.objectHistory(), scope).open();
    }

    private ObjectHistory.Scope captureHistoryScope(EppConnectionService.Status session) {
        try {
            return connections.historyScope(session);
        } catch (IllegalStateException exception) {
            sessionChanged();
            return null;
        }
    }

    private record HistoryResult(EppWireExchange<?> exchange, String warning) {}

    /** Saves before the UI reply callback, even if its window has detached. */
    private CompletableFuture<HistoryResult> recordHistory(
            CompletableFuture<EppWireExchange<?>> task, ObjectHistory.Scope scope) {
        return task.thenApply(
                exchange -> {
                    String warning = "";
                    try {
                        connections.objectHistory().record(scope, exchange);
                    } catch (IOException | RuntimeException exception) {
                        warning =
                                "\n"
                                        + "Предупреждение: команда обработана сервером, но история операций"
                                        + " не сохранена. Требуется проверка доступности и целостности"
                                        + " базы истории SQLite.";
                    }
                    return new HistoryResult(exchange, warning);
                });
    }

    private void showExchange(
            String title, Sent sent, EppWireExchange<?> exchange, String warning) {
        xml.setRequest(exchange.requestXml(), true);
        String code = ReplySummary.code(exchange);
        handles.observe(sent.command(), sent.identifier(), exchange);
        form.suggest(handles);
        VerticalLayout body =
                xml.log()
                        .reply(
                                title,
                                code,
                                ReplySummary.of(exchange) + warning,
                                exchange.requestXml(),
                                "XML запроса",
                                exchange.responseXml(),
                                "XML ответа");
        if ("poll:req".equals(sent.command())
                && exchange.reply().data() instanceof PollResult poll
                && poll.messageId() != null
                && !poll.messageId().isBlank()) offerAck(body, poll.messageId());
        navigation.mark(sent.group(), code);
        String explanation = ReplySummary.explain(exchange.reply().result().code());
        noteIfSessionEnded(
                "Последний ответ сервера: "
                        + code
                        + " "
                        + exchange.reply().result().message()
                        + (explanation.isEmpty() ? "" : "\n" + explanation));
        onStatusChange.run();
    }

    /** {@code danger} paints the confirm button red; {@code facts} become badges under the text. */
    private void confirm(
            String header,
            String text,
            String confirmText,
            boolean danger,
            Runnable onConfirm,
            String... facts) {
        ConfirmDialog confirmation = new ConfirmDialog();
        confirmation.setHeader(header);
        confirmation.setText(confirmationText(text, facts));
        confirmation.setCancelable(true);
        confirmation.setCancelText("Отмена");
        confirmation.setConfirmText(confirmText);
        if (danger) confirmation.setConfirmButtonTheme("error primary");
        confirmation.addConfirmListener(event -> onConfirm.run());
        confirmation.open();
        // A destructive command must not be confirmed by a repeated Enter or Ctrl+Enter.
        if (danger) Ui.focusCancel(confirmation);
    }

    /** Displays the target server and object as badges in the confirmation dialog. */
    private static Component confirmationText(String text, String... facts) {
        HorizontalLayout badges = new HorizontalLayout();
        badges.setWrap(true);
        for (String fact : facts) if (!fact.isBlank()) badges.add(new Badge(fact));
        VerticalLayout content = new VerticalLayout(new Span(text));
        if (badges.getComponentCount() > 0) content.add(badges);
        content.setPadding(false);
        return content;
    }

    private void exchangeFailure(Throwable failure, Sent sent) {
        Throwable cause = unwrap(failure);
        String raw = "";
        String messageId = "";
        StringBuilder text = new StringBuilder(message(cause));
        if (cause instanceof EppWireDecodeException decode) {
            xml.setRequest(decode.requestXml(), true);
            raw = decode.responseXml();
            for (int code : RawResponseXml.resultCodes(raw)) {
                text.append("\nКод в ответе: ").append(code);
                String explanation = ReplySummary.explain(code);
                if (!explanation.isEmpty()) text.append(" — ").append(explanation);
            }
            EppMessageQueue queue = decode.messageQueue();
            if (queue != null) messageId = queue.messageId();
        }
        // A transport failure or timeout after sending leaves a registry change undetermined.
        boolean unknown =
                sent.mutating()
                        && cause instanceof IOException
                        && !(cause instanceof EppWireDecodeException);
        if (unknown)
            text.append(
                    "\nВнимание: исход команды на сервере неизвестен — запрос мог быть выполнен"
                            + " до разрыва соединения или истечения времени ожидания. Перед"
                            + " повторной отправкой требуется проверка объекта командой info.");
        VerticalLayout body = xml.log().failure(text.toString(), raw);
        if (unknown && !sent.identifier().isBlank() && OBJECT_GROUPS.contains(sent.group()))
            ExchangeLog.action(body, infoButton(sent));
        if ("poll:req".equals(sent.command()) && messageId != null && !messageId.isBlank())
            offerAck(body, messageId);
        navigation.mark(sent.group(), "ошибка");
        noteIfSessionEnded(
                "Последняя команда: "
                        + sent.title()
                        + " — "
                        + message(cause)
                        + (unknown
                                ? "\nИсход команды на сервере неизвестен: после входа требуется"
                                        + " проверка объекта командой info."
                                : ""));
        onStatusChange.run();
    }

    /**
     * Runs one server call; both OK buttons stay disabled until it finishes. {@code sent} names the
     * command a failure is attributed to; {@code afterwards}, if any, runs after either outcome.
     */
    private <T> void run(
            CompletableFuture<T> task, Sent sent, Consumer<T> onSuccess, Runnable afterwards) {
        busy = true;
        syncXml();
        UI ui = UI.getCurrent();
        task.whenComplete(
                (value, error) ->
                        ui.access(
                                () -> {
                                    busy = false;
                                    if (error != null) exchangeFailure(error, sent);
                                    else onSuccess.accept(value);
                                    if (afterwards != null) afterwards.run();
                                    syncXml();
                                }));
    }

    static Throwable unwrap(Throwable failure) {
        Throwable cause = failure;
        while (cause instanceof CompletionException && cause.getCause() != null)
            cause = cause.getCause();
        return cause;
    }

    static String message(Throwable cause) {
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
