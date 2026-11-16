package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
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
 * login card or the connected workbench. Work starts only after an EPP login; losing the session
 * brings the login card back. The address names the command group, e.g. {@code /contact}.
 */
@Route("")
public final class MainView extends AppLayout implements HasUrlParameter<String>, HasDynamicTitle {

    private final EppConnectionService connections;

    private final ApplicationShutdown shutdown;

    private final DrawerToggle drawerToggle = new DrawerToggle();

    private final H3 title = new H3();

    private final Badge session = new Badge();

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
        login = new LoginScreen(connections, this::connect);
        workbench = new Workbench(connections, navigation, this::openGroup, this::refreshStatus);
        publicLookup =
                new PublicLookupPanel(lookups, () -> openGroup(NavigationPanel.DEFAULT_GROUP));
        publicLookup.setVisible(false);
        addToNavbar(drawerToggle, titleBar());
        addToDrawer(brand(), Ui.scroller(navigation), sessionCard());
        VerticalLayout content = new VerticalLayout(login, workbench, publicLookup, closed);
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
                    // Inherited by every scroll area, dialogs included: quiet themed scrollbars.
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
        addDetachListener(event -> shutdown.windowClosed(String.valueOf(event.getUI().getUIId())));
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
        Button lookup = new Button("Поиск домена", event -> openGroup("lookup"));
        lookup.addThemeVariants(ButtonVariant.TERTIARY);
        HorizontalLayout bar =
                new HorizontalLayout(title, session, lookup, new ThemeToggle(), settings);
        bar.setWidthFull();
        bar.setAlignItems(Alignment.CENTER);
        bar.expand(title);
        bar.getStyle().set("padding-inline-end", "var(--vaadin-padding-m)");
        return bar;
    }

    private static HorizontalLayout brand() {
        Icon logo = VaadinIcon.CODE.create();
        logo.setColor("var(--aura-accent-text-color)");
        VerticalLayout name =
                new VerticalLayout(
                        new H4("EPP Client"), Ui.secondary(new Span("Клиент реестра KazNIC")));
        name.setPadding(false);
        name.setSpacing(false);
        HorizontalLayout brand = new HorizontalLayout(logo, name);
        brand.setAlignItems(Alignment.CENTER);
        brand.setPadding(true);
        return brand;
    }

    /** Who is logged in and where, with the account switch and the exit at hand. */
    private Card sessionCard() {
        Button logout =
                new Button("Сменить аккаунт", VaadinIcon.SIGN_OUT.create(), event -> logout());
        logout.addThemeVariants(ButtonVariant.TERTIARY);
        logout.setTooltipText("Выйти из EPP и вернуться ко входу");
        Button exit = new Button(VaadinIcon.POWER_OFF.create(), event -> exit());
        exit.addThemeVariants(ButtonVariant.TERTIARY);
        exit.setTooltipText("Закрыть приложение");
        exit.setAriaLabel("Закрыть приложение");
        sessionCard.setHeaderPrefix(avatar);
        sessionCard.addToFooter(logout, exit);
        sessionCard.getStyle().set("margin", "var(--vaadin-gap-s)");
        return sessionCard;
    }

    private static VerticalLayout closedNotice() {
        Icon icon = VaadinIcon.POWER_OFF.create();
        icon.setSize("2.5rem");
        icon.setColor("var(--vaadin-text-color-secondary)");
        VerticalLayout notice =
                new VerticalLayout(
                        icon,
                        new H3("Приложение закрыто"),
                        Ui.secondary(new Span("Вкладку можно закрыть.")));
        notice.setSizeFull();
        notice.setAlignItems(Alignment.CENTER);
        notice.setJustifyContentMode(JustifyContentMode.CENTER);
        notice.setVisible(false);
        return notice;
    }

    private void refreshStatus() {
        EppConnectionService.Status state = connections.status();
        if (!state.connected() && shownSession != null) {
            workbench.clear();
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
        login.show(state);
        showSession(state);
    }

    private void showSession(EppConnectionService.Status state) {
        boolean connected = state.connected();
        drawerToggle.setVisible(connected);
        sessionCard.setVisible(connected);
        // The drawer opens with a session and closes with it; in between it is the user's choice.
        if (connected != drawerForSession) {
            drawerForSession = connected;
            setDrawerOpened(connected && !isOverlay());
        }
        session.removeThemeVariants(BadgeVariant.SUCCESS, BadgeVariant.WARNING, BadgeVariant.ERROR);
        switch (state.phase()) {
            case AUTHENTICATED -> {
                session.setText(state.host() + " · в сети");
                session.addThemeVariants(BadgeVariant.SUCCESS);
            }
            case CONNECTING -> {
                session.setText("Подключение…");
                session.addThemeVariants(BadgeVariant.WARNING);
            }
            case ERROR -> {
                session.setText("Нет сеанса");
                session.addThemeVariants(BadgeVariant.ERROR);
            }
            case DISCONNECTED -> session.setText("Нет сеанса");
        }
        if (connected) {
            avatar.setName(state.login());
            sessionCard.setTitle(state.login());
            sessionCard.setSubtitle(state.host() + " · " + state.profile());
        }
        showTitle(connected);
    }

    private void showTitle(boolean connected) {
        title.setText(
                "lookup".equals(group)
                        ? "Поиск домена"
                        : connected ? CommandCatalog.title(group) : "EPP Client");
    }

    private void connect(Supplier<CompletableFuture<EppConnectionService.Status>> attempt) {
        workbench.clear();
        login.connecting();
        withUi(attempt.get(), ignored -> refreshStatus());
        showSession(connections.status());
    }

    private void logout() {
        workbench.clear();
        session.setText("Завершение сеанса…");
        withUi(connections.logout(), ignored -> refreshStatus());
    }

    private void exit() {
        workbench.clear();
        workbench.setVisible(false);
        login.setVisible(false);
        publicLookup.setVisible(false);
        closed.setVisible(true);
        drawerToggle.setVisible(false);
        setDrawerOpened(false);
        title.setText("EPP Client");
        session.removeThemeVariants(BadgeVariant.SUCCESS);
        session.setText("Приложение закрыто");
        shutdown.exit();
    }

    /** Connection calls: failures land on the login card instead of the XML view. */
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
