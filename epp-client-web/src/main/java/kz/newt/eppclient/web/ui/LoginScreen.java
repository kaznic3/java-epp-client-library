package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.Autocomplete;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.LoginFiles;

/** A compact login form with server profiles and separate local secrets. */
final class LoginScreen extends VerticalLayout {
    private final EppConnectionService connections;
    private final LoginFiles files;
    private final TextField login = new TextField("Логин");
    private final PasswordField password = new PasswordField("Пароль");
    private final Select<Path> profile = new Select<>();
    private final TextField host = new TextField("Сервер");
    private final IntegerField port = new IntegerField("Порт");
    private final Checkbox autoLogin = new Checkbox("Входить автоматически");
    private final Button connectButton = new Button("Войти", VaadinIcon.SIGN_IN.create());
    private final Button refresh = new Button(VaadinIcon.REFRESH.create());
    private final ProgressBar progress = new ProgressBar();
    private final Span status = Ui.secondary(new Span());
    private boolean refreshing;

    LoginScreen(
            EppConnectionService connections,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        this.connections = connections;
        files = connections.loginFiles();
        setSizeFull();
        addClassName("login-screen");
        setAlignItems(Alignment.CENTER);
        getStyle().set("overflow", "auto").set("scrollbar-width", "thin");

        login.setWidthFull();
        login.setPrefixComponent(VaadinIcon.USER.create());
        login.setAutofocus(true);
        login.setAutocomplete(Autocomplete.USERNAME);
        password.setWidthFull();
        password.setPrefixComponent(VaadinIcon.LOCK.create());
        password.setAutocomplete(Autocomplete.CURRENT_PASSWORD);
        profile.setLabel("Профиль");
        profile.setWidthFull();
        profile.setEmptySelectionAllowed(true);
        profile.setEmptySelectionCaption("Без профиля");
        profile.setItemLabelGenerator(LoginScreen::baseName);
        profile.addValueChangeListener(
                event -> {
                    if (!refreshing) fillProfile();
                });
        refresh.addThemeVariants(ButtonVariant.TERTIARY);
        refresh.setAriaLabel("Обновить профили");
        refresh.setTooltipText("Обновить профили");
        refresh.addClickListener(event -> refreshProfiles());
        HorizontalLayout profiles = new HorizontalLayout(profile, refresh);
        profiles.setWidthFull();
        profiles.setAlignItems(Alignment.END);
        profiles.expand(profile);

        host.setWidthFull();
        host.setPrefixComponent(VaadinIcon.SERVER.create());

        port.setValue(4121);
        port.setMin(1);
        port.setMax(65535);
        port.setStepButtonsVisible(false);
        port.setWidth("7rem");
        port.setMinWidth("6rem");
        Div address = new Div(host, port);
        address.addClassName("login-address");
        for (var field : new com.vaadin.flow.component.Component[] {login, password, host, port})
            Ui.requirement(field, true);
        profile.getElement().setAttribute("data-required", "false");
        autoLogin.getElement().setAttribute("data-required", "false");

        connectButton.addThemeVariants(ButtonVariant.PRIMARY);
        connectButton.setWidthFull();
        connectButton.addClassName("login-connect");
        connectButton.addClickListener(event -> connect(onConnect));
        connectButton.addClickShortcut(Key.ENTER).listenOn(login, password, host, port);
        progress.setIndeterminate(true);
        progress.setVisible(false);
        status.setVisible(false);
        status.addClassName("login-status");
        status.getStyle().set("white-space", "pre-line");
        status.getElement().setAttribute("role", "status");
        status.getElement().setAttribute("aria-live", "polite");

        VerticalLayout fields =
                new VerticalLayout(login, password, profiles, address, autoLogin, progress, status);
        fields.setPadding(false);
        fields.setSpacing(false);
        fields.addClassName("login-fields");
        VerticalLayout card = new VerticalLayout(new H2("Вход в EPP"), fields, connectButton);
        card.addClassName("login-card");
        card.setSpacing(false);
        add(card);
        reloadPreferences();
    }

    private void connect(
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        login.setInvalid(login.getValue().isBlank());
        login.setErrorMessage("Введите логин");
        password.setInvalid(password.isEmpty());
        password.setErrorMessage("Введите пароль");
        host.setInvalid(host.getValue().isBlank());
        host.setErrorMessage("Введите адрес сервера");
        port.setInvalid(port.getValue() == null || port.getValue() < 1 || port.getValue() > 65535);
        port.setErrorMessage("Порт от 1 до 65535");
        if (login.isInvalid() || password.isInvalid() || host.isInvalid() || port.isInvalid())
            return;

        String name = login.getValue().trim();
        String secret = password.getValue();
        EppConnectionService.AddressOverride address =
                new EppConnectionService.AddressOverride(host.getValue().trim(), port.getValue());
        try {
            Path selected = profile.getValue();
            if (autoLogin.getValue()) {
                selected =
                        files.saveProfile(selected, name, secret, address.host(), address.port());
                selectProfile(files.profiles(), selected);
                files.savePreferences(selected, true);
                Path saved = selected;
                onConnect.accept(
                        () ->
                                connections.connect(
                                        saved, EppConnectionService.AddressOverride.NONE));
            } else {
                Path chosen = selected;
                boolean unchanged =
                        chosen != null
                                && matches(files.load(chosen).client(), name, secret, address);
                if (chosen != null || Files.exists(files.directory().resolve("login.properties")))
                    files.savePreferences(unchanged ? chosen : null, false);
                onConnect.accept(
                        () ->
                                unchanged
                                        ? connections.connect(
                                                chosen, EppConnectionService.AddressOverride.NONE)
                                        : connections.connectTyped(name, secret, chosen, address));
            }
        } catch (IOException | RuntimeException exception) {
            error(Workbench.message(exception));
        }
    }

    private static boolean matches(
            EppClientConfig config,
            String login,
            String password,
            EppConnectionService.AddressOverride address) {
        return config.login().equals(login)
                && config.password().equals(password)
                && config.host().equals(address.host())
                && config.port() == address.port();
    }

    private void fillProfile() {
        login.clear();
        password.clear();
        host.clear();
        port.setValue(4121);
        login.setInvalid(false);
        password.setInvalid(false);
        host.setInvalid(false);
        port.setInvalid(false);
        showStatus("", false);
        if (profile.getValue() == null) return;
        try {
            EppClientConfig config = files.load(profile.getValue()).client();
            login.setValue(config.login());
            password.setValue(config.password());
            host.setValue(config.host());
            port.setValue(config.port());
        } catch (IOException | RuntimeException exception) {
            showStatus("Не удалось прочитать профиль: " + Workbench.message(exception), true);
        }
    }

    void reloadPreferences() {
        try {
            LoginFiles.Preferences saved = files.preferences();
            selectProfile(files.profiles(), saved.profile());
            autoLogin.setValue(saved.autoLogin());
            fillProfile();
        } catch (IOException | RuntimeException exception) {
            showStatus("Не удалось прочитать настройки: " + Workbench.message(exception), true);
        }
    }

    private void refreshProfiles() {
        try {
            Path selected = profile.getValue();
            List<Path> available = files.profiles();
            Path next = selected != null && available.contains(selected) ? selected : null;
            selectProfile(available, next);
            if (selected != null && next == null) fillProfile();
        } catch (RuntimeException exception) {
            showStatus(Workbench.message(exception), true);
        }
    }

    private void selectProfile(List<Path> available, Path selected) {
        refreshing = true;
        try {
            profile.setItems(available);
            if (selected != null && available.contains(selected)) profile.setValue(selected);
            else profile.clear();
        } finally {
            refreshing = false;
        }
    }

    private static String baseName(Path file) {
        return file == null
                ? "Без профиля"
                : file.getFileName().toString().replaceFirst("(?i)\\.properties$", "");
    }

    void connecting() {
        busy(true);
        showStatus("Подключение…", false);
    }

    void show(EppConnectionService.Status state) {
        busy(state.phase() == EppConnectionService.Phase.CONNECTING);
        if (state.connected() || !state.message().isBlank())
            showStatus(
                    state.connected() ? "" : state.message(),
                    state.phase() == EppConnectionService.Phase.ERROR);
        if (state.connected()) password.clear();
    }

    void error(String message) {
        busy(false);
        showStatus(message, true);
    }

    private void busy(boolean busy) {
        connectButton.setEnabled(!busy);
        refresh.setEnabled(!busy);
        login.setEnabled(!busy);
        password.setEnabled(!busy);
        profile.setEnabled(!busy);
        host.setEnabled(!busy);
        port.setEnabled(!busy);
        autoLogin.setEnabled(!busy);
        progress.setVisible(busy);
    }

    private void showStatus(String text, boolean alert) {
        status.setText(text);
        status.setVisible(!text.isBlank());
        Ui.alert(status, alert);
    }
}
