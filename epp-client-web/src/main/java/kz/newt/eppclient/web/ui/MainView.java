package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.OptionalParameter;
import com.vaadin.flow.router.Route;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kz.newt.eppclient.web.desktop.ApplicationShutdown;
import kz.newt.eppclient.web.session.EppConnectionService;

/**
 * Application shell: the navigation drawer, the title bar with the session state, then either the
 * login card or the connected workbench. The workbench requires an authenticated EPP session;
 * session loss restores the login card. The URL identifies the command group, e.g. {@code
 * /contact}.
 */
@Route("")
public final class MainView extends AppLayout implements HasUrlParameter<String>, HasDynamicTitle {

    private final EppConnectionService connections;

    private final ApplicationShutdown shutdown;

    private final DrawerToggle drawerToggle = new DrawerToggle();

    private final H3 title = new H3();

    /** Status capsule in the title bar; {@code data-state} picks the colour of its dot. */
    private final Span session = new Span();

    private final Span barConnection = new Span();

    private final Span barAccount = new Span();

    private final Span balance = new Span();
    private final Button messages = new Button("Сообщения реестра");
    private Runnable unsubscribe = () -> {};

    private final Card sessionCard = new Card();

    private final Avatar avatar = new Avatar();

    private final NavigationPanel navigation = new NavigationPanel();

    private final LoginScreen login;

    private final Workbench workbench;

    private final PublicLookupPanel publicLookup;

    private final VerticalLayout closed = closedNotice();

    private EppConnectionService.Status shownSession;

    private String group = NavigationPanel.DEFAULT_GROUP;

    private boolean drawerForSession;

    public MainView(
            EppConnectionService connections,
            ApplicationShutdown shutdown,
            kz.newt.eppclient.web.session.PublicLookupService lookups) {
        this.connections = connections;

        this.shutdown = shutdown;
        setPrimarySection(Section.DRAWER);
        login = new LoginScreen(connections, this::connect, this::exit);
        workbench = new Workbench(connections, navigation, this::openGroup, this::refreshStatus);
        publicLookup =
                new PublicLookupPanel(lookups, () -> openGroup(NavigationPanel.DEFAULT_GROUP));
        publicLookup.setVisible(false);
        addToNavbar(drawerToggle, titleBar());
        addToDrawer(brand(), Ui.scroller(navigation), sessionCard());
        VerticalLayout content =
                new VerticalLayout(login, workbench, publicLookup, closed, statusBar());
        content.setSizeFull();
        content.setPadding(false);
        content.setSpacing(false);
        content.setFlexGrow(1, login, workbench, publicLookup, closed);
        setContent(content);
        setDrawerOpened(false);
        refreshStatus();
        addAttachListener(
                event -> {
                    UI ui = event.getUI();
                    unsubscribe.run();
                    unsubscribe =
                            connections.subscribe(
                                    update ->
                                            ui.access(
                                                    () -> {
                                                        refreshStatus();
                                                        refreshIndicators(update.indicators());
                                                        if (!update.notice().isBlank())
                                                            Notification.show(
                                                                    update.notice(),
                                                                    update.warning() ? 10000 : 5000,
                                                                    Notification.Position
                                                                            .BOTTOM_START);
                                                    }));
                    refreshIndicators(connections.indicators());
                    // Theme scrollbar properties are inherited by scroll areas and dialogs.
                    ui.getElement()
                            .getStyle()
                            .set("scrollbar-color", "var(--vaadin-border-color) transparent");
                    String windowId = String.valueOf(ui.getUIId());
                    shutdown.windowOpened(
                            windowId, () -> ui.getInternals().getLastHeartbeatTimestamp());
                    getElement()
                            .executeJs(
                                    "const id = $0;"
                                            + "window.addEventListener('pagehide', () =>"
                                            + " navigator.sendBeacon('/local/window-closed?ui=' + id));",
                                    windowId);
                    connections
                            .startup()
                            .whenComplete(
                                    (status, error) -> event.getUI().access(this::refreshStatus));
                });
        addDetachListener(
                event -> {
                    unsubscribe.run();
                    shutdown.windowClosed(String.valueOf(event.getUI().getUIId()));
                });
    }

    @Override
    public void setParameter(BeforeEvent event, @OptionalParameter String parameter) {
        if (parameter != null
                && !"lookup".equals(parameter)
                && !NavigationPanel.GROUPS.contains(parameter)) {
            event.forwardTo("");
            return;
        }
        group = parameter == null ? NavigationPanel.DEFAULT_GROUP : parameter;
        showTitle(connections.status().connected());
        if (!"lookup".equals(group)) workbench.selectGroup(group);
        refreshStatus();
    }

    @Override
    public String getPageTitle() {
        return ("lookup".equals(group) ? "Поиск домена" : CommandCatalog.title(group))
                + " · EPP Client";
    }

    /** A journal parameter of another group switches groups the way a navigation link does. */
    private void openGroup(String target) {
        getUI().ifPresent(ui -> ui.navigate(MainView.class, target));
    }

    private HorizontalLayout titleBar() {
        Button settings =
                new Button(
                        "Настройки входа",
                        VaadinIcon.COG.create(),
                        event ->
                                new LoginPreferencesDialog(connections, login::reloadPreferences)
                                        .open());
        settings.addThemeVariants(ButtonVariant.TERTIARY);
        Button lookup =
                new Button(
                        "Поиск домена", VaadinIcon.SEARCH.create(), event -> openGroup("lookup"));
        lookup.addThemeVariants(ButtonVariant.TERTIARY);
        session.addClassName("epp-status-capsule");
        session.getElement().setAttribute("role", "status");
        balance.addClassName("epp-balance");
        balance.setVisible(false);
        messages.addThemeVariants(ButtonVariant.TERTIARY);
        messages.setVisible(false);
        messages.addClickListener(
                event -> {
                    if (connections.status().connected())
                        new RegistryMessagesDialog(connections).open();
                });
        // Title on the left, the capsule in the middle, the window actions on the right.
        Span spacer = new Span();
        HorizontalLayout bar =
                new HorizontalLayout(
                        title,
                        session,
                        balance,
                        spacer,
                        messages,
                        lookup,
                        new ThemeToggle(),
                        settings);
        bar.addClassName("epp-titlebar");
        bar.setWidthFull();
        bar.setSpacing(false);
        bar.setAlignItems(Alignment.CENTER);
        bar.setFlexGrow(1, title, spacer);
        return bar;
    }

    /** Bottom telemetry strip: connection, account and protocol, all in monospace. */
    private Div statusBar() {
        barAccount.addClassName("epp-statusbar-center");
        Span protocol = new Span("EPP 1.0 · RFC 5730");
        Div bar = new Div(barConnection, barAccount, protocol);
        bar.addClassName("epp-statusbar");
        return bar;
    }

    private static HorizontalLayout brand() {
        Icon logo = VaadinIcon.CODE.create();
        VerticalLayout name =
                new VerticalLayout(new H4("EPP Client"), new Span("KazNIC · EPP 1.0"));
        name.setPadding(false);
        name.setSpacing(false);
        HorizontalLayout brand = new HorizontalLayout(logo, name);
        brand.addClassName("epp-brand");
        brand.setAlignItems(Alignment.CENTER);
        return brand;
    }

    /** Session identity and endpoint with account-switching and application-exit controls. */
    private Card sessionCard() {
        Button logout =
                new Button(
                        "Сменить учётную запись", VaadinIcon.SIGN_OUT.create(), event -> logout());
        logout.addThemeVariants(ButtonVariant.TERTIARY);
        logout.setTooltipText("Завершить EPP-сеанс и открыть форму подключения");
        Button exit = new Button(VaadinIcon.POWER_OFF.create(), event -> exit());
        exit.addThemeVariants(ButtonVariant.TERTIARY);
        exit.setTooltipText("Закрыть приложение");
        exit.setAriaLabel("Закрыть приложение");
        sessionCard.setHeaderPrefix(avatar);
        sessionCard.addToFooter(logout, exit);
        sessionCard.addClassName("epp-session-card");
        return sessionCard;
    }

    private static VerticalLayout closedNotice() {
        VerticalLayout notice =
                new VerticalLayout(
                        new Span("РАБОТА ПРИЛОЖЕНИЯ ЗАВЕРШЕНА"), new Span("EPP-сеанс закрыт"));
        notice.addClassName("epp-empty");
        notice.setSpacing(false);
        notice.setSizeFull();
        notice.setAlignItems(Alignment.CENTER);
        notice.setJustifyContentMode(JustifyContentMode.CENTER);
        notice.setVisible(false);
        return notice;
    }

    private void refreshStatus() {
        EppConnectionService.Status state = connections.status();
        if (!state.connected() && shownSession != null) {
            // A lost session keeps the journal: it holds the reply that ended the session.
            workbench.suspend();
            login.reloadPreferences();
        }
        if (state.connected() && shownSession != state) {
            shownSession = state;
            workbench.sessionConnected();
        } else if (!state.connected()) {
            shownSession = null;
        }
        boolean searching = "lookup".equals(group);
        publicLookup.setVisible(searching);
        login.setVisible(!searching && !state.connected());
        workbench.setVisible(!searching && state.connected());
        login.show(state, workbench.sessionEndNote());
        showSession(state);
    }

    private void showSession(EppConnectionService.Status state) {
        boolean connected = state.connected();
        drawerToggle.setVisible(connected);
        sessionCard.setVisible(connected);
        // Session transitions set drawer visibility; manual toggling applies within the session.
        if (connected != drawerForSession) {
            drawerForSession = connected;
            setDrawerOpened(connected && !isOverlay());
        }
        switch (state.phase()) {
            case AUTHENTICATED -> capsule("online", state.host() + " · СЕАНС АКТИВЕН");
            case CONNECTING -> capsule("connecting", "TLS-ПОДКЛЮЧЕНИЕ…");
            case ERROR -> capsule("error", "ОШИБКА · НЕТ СЕАНСА");
            case DISCONNECTED -> capsule("offline", "НЕТ СЕАНСА");
        }
        barConnection.setText(connected ? "● " + state.host() : "○ OFFLINE");
        barConnection.getElement().setAttribute("data-state", connected ? "online" : "offline");
        barAccount.setText(connected ? state.login() + " · профиль " + state.profile() : "");
        if (connected) {
            avatar.setName(state.login());
            sessionCard.setTitle(state.login());
            sessionCard.setSubtitle(state.host() + " · " + state.profile());
        }
        showTitle(connected);
        refreshIndicators(connections.indicators());
    }

    private void refreshIndicators(EppConnectionService.Indicators value) {
        boolean connected = connections.status().connected();
        messages.setVisible(connected);
        boolean current = connected && value.session() == connections.status();
        messages.setText(
                "Сообщения реестра"
                        + (current && value.queueCount() != null
                                ? " (" + value.queueCount() + ")"
                                : ""));
        balance.setVisible(current && value.account() != null);
        if (!current || value.account() == null) return;
        var account = value.account();
        balance.setText("Баланс: " + amount(account.balance()));
        balance.getElement().getThemeList().set("error", value.lowBalance());
        balance.getElement()
                .setAttribute(
                        "title",
                        "Кредитный лимит: "
                                + amount(account.creditLimit())
                                + " · Заблокировано: "
                                + amount(account.lockedAmount())
                                + " · Получено: "
                                + value.accountAt());
    }

    private static String amount(java.math.BigDecimal value) {
        return value == null ? "—" : value.toPlainString();
    }

    private void capsule(String state, String text) {
        session.setText(text);
        session.getElement().setAttribute("data-state", state);
    }

    private void showTitle(boolean connected) {
        title.setText(
                "lookup".equals(group)
                        ? "Поиск домена"
                        : connected ? CommandCatalog.title(group) : "EPP Client");
    }

    private void connect(Supplier<CompletableFuture<EppConnectionService.Status>> attempt) {
        // The journal stays until the session is known: another account clears it there.
        workbench.suspend();
        login.connecting();
        withUi(attempt.get(), ignored -> refreshStatus());
        showSession(connections.status());
    }

    private void logout() {
        confirmJournalLoss(
                "Сменить учётную запись?",
                "Сменить учётную запись",
                () -> {
                    workbench.clear();
                    capsule("connecting", "LOGOUT…");
                    withUi(connections.logout(), ignored -> refreshStatus());
                });
    }

    private void exit() {
        confirmJournalLoss("Закрыть приложение?", "Закрыть приложение", this::shutdown);
    }

    /**
     * Asks before an action that discards a non-empty exchange journal; the XML of requests and
     * replies exists nowhere else. The dialog offers the journal as a ZIP download.
     */
    private void confirmJournalLoss(String header, String confirmText, Runnable action) {
        int size = workbench.journalSize();
        if (size == 0) {
            action.run();
            return;
        }
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(header);
        VerticalLayout text =
                new VerticalLayout(
                        new Span(
                                "Журнал обмена ("
                                        + ExchangeLog.records(size)
                                        + ") будет очищен. XML запросов и ответов не сохраняется в"
                                        + " истории операций."),
                        workbench.journalDownload());
        text.setPadding(false);
        dialog.setText(text);
        dialog.setCancelable(true);
        dialog.setCancelText("Отмена");
        dialog.setConfirmText(confirmText);
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> action.run());
        dialog.open();
        Ui.focusCancel(dialog);
    }

    private void shutdown() {
        workbench.clear();
        workbench.setVisible(false);
        login.setVisible(false);
        publicLookup.setVisible(false);
        closed.setVisible(true);
        drawerToggle.setVisible(false);
        setDrawerOpened(false);
        title.setText("EPP Client");
        capsule("offline", "ПРОЦЕСС ЗАВЕРШЁН");
        barConnection.setText("○ OFFLINE");
        barAccount.setText("");
        shutdown.exit();
    }

    /** Routes connection failures to the login card rather than the XML view. */
    private <T> void withUi(CompletableFuture<T> task, Consumer<T> onSuccess) {
        UI ui = UI.getCurrent();
        task.whenComplete(
                (value, error) ->
                        ui.access(
                                () -> {
                                    if (error != null) {
                                        refreshStatus();
                                        if (!connections.status().connected())
                                            login.error(
                                                    "Ошибка: "
                                                            + Workbench.message(
                                                                    Workbench.unwrap(error)));
                                    } else onSuccess.accept(value);
                                }));
    }
}
