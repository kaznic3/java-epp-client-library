package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import kz.newt.eppclient.EppPreparedRequest;
import kz.newt.eppclient.EppWireDecodeException;
import kz.newt.eppclient.EppWireExchange;
import kz.newt.eppclient.EppWireGreeting;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.DetachedSignature;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.ManualXmlInspector;
import kz.newt.eppclient.web.session.ReplySummary;

/**
 * The connected workspace: navigation, the form with the manual XML under it, and the journal. It
 * turns form input into a previewed request, sends it once, and routes the reply to the exchange
 * log and the navigation marks.
 */
final class Workbench extends SplitLayout {
    private final EppConnectionService connections;
    private final Runnable onStatusChange;
    private final NavigationPanel navigation;
    private final CommandForm form;
    private final XmlView xml;

    private EppPreparedRequest<?> prepared;
    private EppConnectionService.Status preparedSession;
    private long previewRevision;
    private boolean busy;

    /** {@code onStatusChange} lets the shell react when a reply ends or replaces the session. */
    Workbench(
            EppConnectionService connections,
            Runnable onStatusChange,
            Runnable onLogout,
            Runnable onExit) {
        this.connections = connections;
        this.onStatusChange = onStatusChange;
        setSizeFull();
        setMinHeight("0");
        navigation = new NavigationPanel(this::selectGroup, onLogout, onExit);
        form =
                new CommandForm(
                        this::requestPreview,
                        this::sendForm,
                        this::requestPreview,
                        () -> connections.status().connected());

        xml = new XmlView(this::sendXml, this::reuseParameter);
        Scroller formScroller = new Scroller(form);
        formScroller.setSizeFull();
        formScroller.setMinHeight("0");
        formScroller.setScrollDirection(Scroller.ScrollDirection.VERTICAL);

        // Middle column: the form above the manual XML; the right column is the journal only.
        SplitLayout formAndXml = new SplitLayout(formScroller, xml);
        formAndXml.setOrientation(SplitLayout.Orientation.VERTICAL);
        formAndXml.setSizeFull();
        formAndXml.setMinHeight("0");
        formAndXml.setSplitterPosition(55);
        VerticalLayout middle = new VerticalLayout(formAndXml);
        middle.setSizeFull();
        middle.setMinHeight("0");
        middle.setMinWidth("20rem");
        middle.setPadding(false);
        middle.setSpacing(false);
        xml.onExpandedChange(
                expanded -> {
                    middle.removeAll();
                    if (expanded) {
                        formAndXml.addToPrimary(formScroller);
                        formAndXml.addToSecondary(xml);
                        middle.add(formAndXml);
                    } else {
                        // Without a splitter the form takes all space above the XML header.
                        middle.add(formScroller, xml);
                        middle.expand(formScroller);
                    }
                });

        SplitLayout content = new SplitLayout(middle, xml.journal());
        content.setSizeFull();
        content.setMinHeight("0");
        content.setSplitterPosition(50);
        addToPrimary(navigation);
        addToSecondary(content);
        setSplitterPosition(18);
    }

    void selectGroup(String group) {
        navigation.select(group);
        form.selectGroup(group);
        requestPreview();
        form.focusIdentifier();
    }

    /**
     * Puts a journal parameter back into the current session: switches group and fills the input.
     */
    private void reuseParameter(ExchangeLog.Parameter parameter) {
        String group = groupOf(parameter.label(), form.group());
        if (!group.equals(form.group()) && NavigationPanel.GROUPS.contains(group))
            selectGroup(group);
        form.setIdentifier(parameter.value());
    }

    /** Infers the command group from a parameter name, e.g. {@code domain:name → domain}. */
    private static String groupOf(String label, String current) {
        if (label.startsWith("domain:")) return "domain";
        if (label.startsWith("contact:")) return "contact";
        if (label.startsWith("host:")) return "host";
        if (label.startsWith("poll:") || "message id".equals(label)) return "poll";
        return current;
    }

    void setHost(String text) {
        xml.setHost(text);
    }

    void sessionConnected() {
        form.setDefaults(connections.formDefaults());
        selectGroup(form.group());
    }

    /** Forgets the requests, replies and inputs of this page, e.g. on logout. */
    void clear() {
        ++previewRevision;
        prepared = null;
        preparedSession = null;
        busy = false;
        form.setDefaults(Map.of());
        form.clear();
        xml.setRequest("", false);
        xml.log().clear();
        navigation.clearMarks();
        syncXml();
    }

    // ---------- preview ----------

    private void requestPreview() {
        long revision = ++previewRevision;
        prepared = null;
        preparedSession = null;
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
            CompletableFuture<String> preview =
                    "session:hello".equals(command)
                            ? connections.helloPreview()
                            : connections.passwordPreview(form.newPassword());
            UI ui = UI.getCurrent();
            preview.whenComplete(
                    (value, error) ->
                            ui.access(
                                    () -> {
                                        if (revision != previewRevision) return;
                                        if (previewSession != connections.status()) {
                                            form.error(
                                                    "EPP-сеанс изменился. Подготовьте запрос заново.");
                                            return;
                                        }
                                        if (error != null) {
                                            form.error("Ошибка: " + message(unwrap(error)));
                                            return;
                                        }
                                        xml.setRequest(value, false);
                                        formReady(true);
                                    }));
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
        UI ui = UI.getCurrent();
        connections
                .prepare(form.group(), form.operation(), form.identifier(), form.fields())
                .whenComplete(
                        (value, error) ->
                                ui.access(
                                        () -> {
                                            if (revision != previewRevision) return;
                                            if (previewSession != connections.status()) {
                                                form.error(
                                                        "EPP-сеанс изменился. Подготовьте запрос заново.");
                                                return;
                                            }
                                            if (error != null) {
                                                form.error("Ошибка: " + message(unwrap(error)));
                                                return;
                                            }
                                            prepared = value;
                                            preparedSession = previewSession;
                                            xml.setRequest(value.xml(), false);
                                            formReady(!busy);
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

    private void prepareAndSendAccountInfo() {
        EppConnectionService.Status selectedSession = connections.status();
        if (!selectedSession.connected()) {
            form.error("Нет активного EPP-сеанса. Подключитесь снова.");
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
                                                        "EPP-сеанс изменился. Подготовьте запрос заново.");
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
                                            submitPrepared(value, selectedSession);
                                        }));
    }

    private void sendPrepared(String command) {
        EppPreparedRequest<?> selected = prepared;
        EppConnectionService.Status selectedSession = preparedSession;
        if (selected == null || selectedSession == null) {
            form.error("Запрос ещё не подготовлен. Проверьте поля формы и повторите попытку.");
            return;
        }
        if (selectedSession != connections.status()) {
            prepared = null;
            preparedSession = null;
            formReady(false);
            form.error("EPP-сеанс изменился. Подготовьте запрос заново.");
            onStatusChange.run();
            return;
        }
        if (!needsConfirmation(command)) {
            submitPrepared(selected, selectedSession);
            return;
        }
        confirm(
                "Отправить " + command + "?",
                "Команда будет отправлена на "
                        + connections.status().host()
                        + " для "
                        + form.identifier()
                        + ". Проверьте XML: операция изменит данные реестра.",
                "Отправить команду",
                () -> {
                    if (prepared == selected && preparedSession == selectedSession)
                        submitPrepared(selected, selectedSession);
                });
    }

    /** Every command that changes registry data asks first; reads go straight out. */
    private boolean needsConfirmation(String command) {
        return switch (command) {
            case "poll:ack",
                    "domain:status",
                    "domain:create",
                    "domain:update",
                    "domain:renew",
                    "domain:restore",
                    "domain:delete",
                    "contact:status",
                    "contact:create",
                    "contact:update",
                    "contact:delete",
                    "host:create",
                    "host:update",
                    "host:delete",
                    "tools:sign-send" ->
                    true;
            case "domain:transfer", "contact:transfer" ->
                    form.transferAction() != TransferAction.QUERY;
            default -> false;
        };
    }

    private void submitPrepared(
            EppPreparedRequest<?> selected, EppConnectionService.Status selectedSession) {
        if (connections.status() != selectedSession) {
            prepared = null;
            preparedSession = null;
            formReady(false);
            form.error("EPP-сеанс изменился. Подготовьте запрос заново.");
            onStatusChange.run();
            return;
        }
        String identifier = form.identifier();
        String title = identifier.isBlank() ? form.command() : form.command() + " · " + identifier;
        prepared = null;
        preparedSession = null;
        formReady(false);
        xml.setRequest(selected.xml(), true);
        xml.log().request(title, selected.xml(), "XML запроса");
        xml.log().waiting("Ожидание ответа сервера…");
        run(
                connections.execute(selected, selectedSession),
                exchange -> showExchange(title, exchange));
    }

    private void hello() {
        String request = xml.text();
        ++previewRevision;
        prepared = null;
        formReady(false);
        xml.setRequest(request, true);
        xml.log().request("session:hello", request, "XML запроса");
        xml.log().waiting("Ожидание приветствия сервера…");
        run(connections.hello(), this::showGreeting);
    }

    private void showGreeting(EppWireGreeting exchange) {
        xml.setRequest(exchange.requestXml(), true);
        xml.log()
                .reply(
                        "Приветствие сервера",
                        "greeting",
                        ReplySummary.greeting(exchange),
                        exchange.responseXml(),
                        "XML ответа");
        navigation.mark(form.group(), "✓");
        formReady(true);
    }

    private void confirmPasswordChange() {
        String password = form.newPassword();
        if (!form.missingInput().isEmpty()) return;
        EppConnectionService.Status state = connections.status();
        confirm(
                "Сменить пароль " + state.login() + "?",
                "Текущий сеанс завершится, затем клиент войдёт на "
                        + state.host()
                        + " с новым паролем. После успеха пароль будет записан в файл аккаунта.",
                "Сменить пароль",
                () -> {
                    if (connections.status() != state) {
                        form.error("EPP-сеанс изменился. Подготовьте смену пароля заново.");
                        onStatusChange.run();
                        return;
                    }
                    submitPasswordChange(password, state);
                });
    }

    private void submitPasswordChange(
            String password, EppConnectionService.Status selectedSession) {
        ++previewRevision;
        formReady(false);
        form.clearPasswords();
        xml.log().request("session:passwd", xml.text(), "XML запроса (пароли скрыты)");
        xml.log().waiting("Смена пароля…");
        run(
                connections.changePassword(password, selectedSession),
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
                        text.append("\nВНИМАНИЕ: пароль на сервере изменён, но файл ")
                                .append(result.accountFile())
                                .append(" не обновлён (")
                                .append(result.fileError())
                                .append("). Сейчас же впишите новый пароль в credentials.password,")
                                .append(" иначе следующий вход не пройдёт.");
                    }
                    String code = ReplySummary.code(result.exchange());
                    xml.log()
                            .reply(
                                    "session:passwd",
                                    code,
                                    text.toString(),
                                    result.exchange().responseXml(),
                                    "XML ответа");
                    navigation.mark(form.group(), code);
                    onStatusChange.run();
                });
    }

    private void identityDocument() {
        String name = form.identifier();
        long revision = previewRevision;
        formReady(false);
        xml.log().request("tools:sign-doc · " + name, "", "");
        xml.log().waiting("Читаю домен и контакт регистранта…");
        run(
                connections.identityDocument(name),
                result -> {
                    String requests =
                            "domain:info\n"
                                    + result.domainInfo().requestXml()
                                    + "\n\ncontact:info\n"
                                    + result.contactInfo().requestXml();
                    String responses =
                            "domain:info\n"
                                    + result.domainInfo().responseXml()
                                    + "\n\ncontact:info\n"
                                    + result.contactInfo().responseXml();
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
                    String fileName =
                            result.document().domainName().replaceAll("[^A-Za-z0-9.-]", "_")
                                    + "-identity-"
                                    + UUID.randomUUID().toString().substring(0, 8)
                                    + ".txt";
                    Anchor download =
                            new Anchor(
                                    DownloadHandler.fromInputStream(
                                            event ->
                                                    new DownloadResponse(
                                                            new ByteArrayInputStream(bytes),
                                                            fileName,
                                                            "text/plain; charset=utf-8",
                                                            bytes.length)),
                                    "⬇ Скачать документ для подписи");
                    bubble.addComponentAtIndex(1, new Div(download));
                    if (revision == previewRevision && "tools:sign-doc".equals(form.command())) {
                        xml.setRequest(requests, true);
                        formReady(true);
                    }
                });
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
                });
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
            submitManual(draft, inspection.action());
            return;
        }
        EppConnectionService.Status confirmedSession = connections.status();
        confirm(
                "Отправить " + inspection.action() + "?",
                "XML будет отправлен на "
                        + confirmedSession.host()
                        + " без изменений. Проверьте запрос: он может изменить данные реестра.",
                "Отправить XML",
                () -> {
                    if (!draft.equals(xml.text()) || confirmedSession != connections.status()) {
                        xml.error("XML или сеанс изменились. Проверьте запрос и нажмите OK снова.");
                        return;
                    }
                    submitManual(draft, inspection.action());
                });
    }

    private void submitManual(String draft, String action) {
        EppConnectionService.Status selectedSession = connections.status();
        if (!selectedSession.connected()) {
            xml.error("Нет активного EPP-сеанса. Подключитесь снова.");
            onStatusChange.run();
            return;
        }
        String title = "XML · " + action;
        ++previewRevision;
        prepared = null;
        preparedSession = null;
        formReady(false);
        xml.setRequest(draft, true);
        xml.log().request(title, draft, "XML запроса");
        xml.log().waiting("Ожидание ответа сервера…");
        run(
                connections.executeXml(draft, selectedSession),
                exchange -> showExchange(title, exchange));
    }

    private void showExchange(String title, EppWireExchange<?> exchange) {
        xml.setRequest(exchange.requestXml(), true);
        String code = ReplySummary.code(exchange);
        xml.log()
                .reply(
                        title,
                        code,
                        ReplySummary.of(exchange),
                        exchange.responseXml(),
                        "XML ответа");
        navigation.mark(form.group(), code);
        onStatusChange.run();
    }

    private void confirm(String header, String text, String confirmText, Runnable onConfirm) {
        ConfirmDialog confirmation = new ConfirmDialog();
        confirmation.setHeader(header);
        confirmation.setText(text);
        confirmation.setCancelable(true);
        confirmation.setCancelText("Отмена");
        confirmation.setConfirmText(confirmText);
        confirmation.addConfirmListener(event -> onConfirm.run());
        confirmation.open();
    }

    private void exchangeFailure(Throwable failure) {
        Throwable cause = unwrap(failure);
        String raw = "";
        if (cause instanceof EppWireDecodeException decode) {
            xml.setRequest(decode.requestXml(), true);
            raw = decode.responseXml();
        }
        xml.log().failure(message(cause), raw);
        navigation.mark(form.group(), "ошибка");
        onStatusChange.run();
    }

    /** Runs one server call; both OK buttons stay disabled until it finishes. */
    private <T> void run(CompletableFuture<T> task, Consumer<T> onSuccess) {
        busy = true;
        syncXml();
        UI ui = UI.getCurrent();
        task.whenComplete(
                (value, error) ->
                        ui.access(
                                () -> {
                                    busy = false;
                                    if (error != null) exchangeFailure(error);
                                    else onSuccess.accept(value);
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
