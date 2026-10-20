package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import kz.newt.eppclient.web.session.EppConnectionService;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Application shell: the top bar, then either the login card or the connected workbench. Work
 * starts only after an EPP login; losing the session brings the login card back.
 */
@Route("")
@PageTitle("EPP Client")
public final class MainView extends Div {
    private final EppConnectionService connections;
    private final ConfigurableApplicationContext application;
    private final Span topSubtitle = new Span();
    private final LoginScreen login;
    private final Workbench workbench;

    public MainView(EppConnectionService connections, ConfigurableApplicationContext application) {
        this.connections = connections;
        this.application = application;
        addClassName("tg-app");
        login = new LoginScreen(connections, this::connect);
        workbench = new Workbench(connections, this::refreshStatus, this::logout, this::exit);
        add(topBar(), login, workbench);
        workbench.selectGroup("domain");
        refreshStatus();
        addAttachListener(
                event ->
                        connections
                                .startup()
                                .whenComplete(
                                        (status, error) ->
                                                event.getUI().access(this::refreshStatus)));
    }

    private Div topBar() {
        Div avatar = new Div(VaadinIcon.CODE.create());
        avatar.addClassNames("tg-avatar", "small", "c-domain");
        Span title = new Span("EPP Client");
        title.addClassName("tg-title");
        topSubtitle.addClassName("tg-subtitle");
        Div titles = new Div(title, topSubtitle);
        titles.addClassName("tg-titles");
        Div bar = new Div(avatar, titles);
        bar.addClassName("tg-topbar");
        return bar;
    }

    private void refreshStatus() {
        EppConnectionService.Status state = connections.status();
        if (!state.connected() && workbench.isVisible()) workbench.clear();
        login.setVisible(!state.connected());
        workbench.setVisible(state.connected());
        login.show(state);
        topSubtitle.setText(
                state.connected()
                        ? state.login() + " · " + state.host() + " · " + state.profile()
                        : state.message());
        topSubtitle.setClassName("online", state.connected());
        workbench.setHost(state.connected() ? state.host() + " · в сети" : "нет сеанса");
    }

    private void connect(Path file) {
        workbench.clear();
        login.connecting();
        withUi(connections.connect(file), ignored -> refreshStatus());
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
        topSubtitle.removeClassName("online");
        connections
                .logout()
                .whenComplete(
                        (ignored, failure) ->
                                new Thread(
                                                () -> {
                                                    application.close();
                                                    System.exit(0);
                                                },
                                                "epp-application-exit")
                                        .start());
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
