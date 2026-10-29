package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kz.newt.eppclient.web.desktop.ApplicationShutdown;
import kz.newt.eppclient.web.session.EppConnectionService;

/**
 * Application shell: the top bar, then either the login card or the connected workbench. Work
 * starts only after an EPP login; losing the session brings the login card back.
 */
@Route("")
@PageTitle("EPP Client")
public final class MainView extends VerticalLayout {

    private final EppConnectionService connections;

    private final ApplicationShutdown shutdown;

    private final Span topSubtitle = new Span();

    private final LoginScreen login;

    private final Workbench workbench;

    private EppConnectionService.Status shownSession;

    public MainView(EppConnectionService connections, ApplicationShutdown shutdown) {
        this.connections = connections;

        this.shutdown = shutdown;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        login = new LoginScreen(connections, this::connect);
        workbench = new Workbench(connections, this::refreshStatus, this::logout, this::exit);
        add(topBar(), login, workbench);
        setFlexGrow(1, login, workbench);
        workbench.selectGroup("domain");
        refreshStatus();
        addAttachListener(
                event -> {
                    UI ui = event.getUI();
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

    private HorizontalLayout topBar() {
        VerticalLayout titles = new VerticalLayout(new H2("EPP Client"), topSubtitle);
        titles.setPadding(false);
        titles.setSpacing(false);
        HorizontalLayout bar = new HorizontalLayout(VaadinIcon.CODE.create(), titles);
        bar.setWidthFull();
        bar.setPadding(true);
        bar.setAlignItems(Alignment.CENTER);
        bar.expand(titles);
        bar.add(
                new Button(
                        "Настройки входа",
                        VaadinIcon.COG.create(),
                        event ->
                                new LoginPreferencesDialog(connections, login::reloadPreferences)
                                        .open()));
        return bar;
    }

    private void refreshStatus() {
        EppConnectionService.Status state = connections.status();
        if (!state.connected() && workbench.isVisible()) workbench.clear();
        if (state.connected() && shownSession != state) {
            shownSession = state;
            workbench.sessionConnected();
        } else if (!state.connected()) {
            shownSession = null;
        }
        login.setVisible(!state.connected());
        workbench.setVisible(state.connected());
        login.show(state);
        topSubtitle.setText(
                state.connected()
                        ? state.login() + " · " + state.host() + " · " + state.profile()
                        : state.message());
        workbench.setHost(state.connected() ? state.host() + " · в сети" : "нет сеанса");
    }

    private void connect(Supplier<CompletableFuture<EppConnectionService.Status>> attempt) {
        workbench.clear();
        login.connecting();
        withUi(attempt.get(), ignored -> refreshStatus());
    }

    private void logout() {
        workbench.clear();
        topSubtitle.setText("Завершение сеанса…");
        withUi(connections.logout(), ignored -> refreshStatus());
    }

    private void exit() {
        workbench.clear();
        workbench.setVisible(false);
        login.setVisible(false);
        topSubtitle.setText("Приложение закрыто. Вкладку можно закрыть.");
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
