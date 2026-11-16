package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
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
import kz.newt.eppclient.web.desktop.FolderOpener;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.LoginFiles;

/**
 * Connection form with one account per {@code profiles/<login>.properties} file. Changes to saved
 * settings are persisted after explicit confirmation.
 */
final class LoginScreen extends VerticalLayout {
    private final EppConnectionService connections;
    private final LoginFiles files;
    private final Button openFolder = new Button(VaadinIcon.FOLDER_OPEN_O.create());
    private final Button exit = new Button("Завершить сеанс", VaadinIcon.POWER_OFF.create());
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
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect,
            Runnable onExit) {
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
        openFolder.addThemeVariants(ButtonVariant.TERTIARY);
        openFolder.setAriaLabel("Открыть папку профилей");
        openFolder.setTooltipText("Открыть папку профилей в Проводнике");
        openFolder.addClickListener(event -> openProfilesFolder());
        HorizontalLayout profiles = new HorizontalLayout(profile, refresh, openFolder);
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
        // The intro separates the title from the first field; .login-intro sets its spacing.
        Span intro = new Span("EPP 1.0 / TLS · реестр KazNIC");
        intro.addClassName("login-intro");
        exit.addThemeVariants(ButtonVariant.TERTIARY);
        exit.addClassName("login-exit");
        exit.setTooltipText("Закрыть приложение EPP Client");
        exit.addClickListener(event -> onExit.run());
        VerticalLayout card =
                new VerticalLayout(new H2("Вход в EPP"), intro, fields, connectButton, exit);
        card.addClassName("login-card");
        card.setSpacing(false);
        add(card);
        reloadPreferences();
    }

    private void connect(
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        login.setInvalid(login.getValue().isBlank());
        login.setErrorMessage("Требуется логин");
        password.setInvalid(password.isEmpty());
        password.setErrorMessage("Требуется пароль");
        host.setInvalid(host.getValue().isBlank());
        host.setErrorMessage("Требуется адрес сервера");
        port.setInvalid(port.getValue() == null || port.getValue() < 1 || port.getValue() > 65535);
        port.setErrorMessage("Допустимый диапазон порта: 1–65535");
        if (login.isInvalid() || password.isInvalid() || host.isInvalid() || port.isInvalid())
            return;

        String name = login.getValue().trim();
        String secret = password.getValue();
        EppConnectionService.AddressOverride address =
                new EppConnectionService.AddressOverride(host.getValue().trim(), port.getValue());
        try {
            Path selected = profile.getValue();
            // The chosen profile, unchanged: log in from the file, no questions.
            if (selected != null && matches(files.load(selected).client(), name, secret, address)) {
                connectSaved(selected, onConnect);
                return;
            }
            // The typed login already has its file with exactly these values.
            Path own = files.profileFor(name);
            boolean exists = Files.isRegularFile(own);
            if (exists && matches(files.load(own).client(), name, secret, address)) {
                selectProfile(files.profiles(), own);
                connectSaved(own, onConnect);
                return;
            }
            // Something differs: ask before writing profiles/<login>.properties. TLS and other
            // server settings come from the chosen profile or another one for the same host.
            Path base = selected != null ? selected : files.profileForHost(address.host());
            confirmSave(own, exists, base, name, secret, address, onConnect);
        } catch (IOException | RuntimeException exception) {
            error(Workbench.message(exception));
        }
    }

    private void connectSaved(
            Path saved,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect)
            throws IOException {
        files.savePreferences(saved, autoLogin.getValue());
        onConnect.accept(
                () -> connections.connect(saved, EppConnectionService.AddressOverride.NONE));
    }

    private void confirmSave(
            Path own,
            boolean exists,
            Path base,
            String name,
            String secret,
            EppConnectionService.AddressOverride address,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        String file = files.relative(own);
        StringBuilder text =
                new StringBuilder(
                        exists
                                ? "Логин, пароль или сервер отличаются от сохранённых в "
                                        + file
                                        + ". Обновить файл?"
                                : "Будет создан файл " + file + ": сервер, порт, логин и пароль.");
        if (!exists && base != null && files.isTemplate(base))
            text.append(" Шаблон ")
                    .append(baseName(base))
                    .append(" станет этим профилем, исходник уйдёт в папку old.");
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Сохранить конфигурацию?");
        dialog.setText(text.toString());
        dialog.setConfirmText("Сохранить и войти");
        dialog.setRejectable(true);
        dialog.setRejectText("Войти без сохранения");
        dialog.setCancelable(true);
        dialog.setCancelText("Отмена");
        dialog.addConfirmListener(
                event -> {
                    try {
                        Path saved =
                                files.saveProfile(
                                        name, secret, address.host(), address.port(), base);
                        selectProfile(files.profiles(), saved);
                        connectSaved(saved, onConnect);
                    } catch (IOException | RuntimeException exception) {
                        error("Не удалось сохранить профиль: " + Workbench.message(exception));
                    }
                });
        dialog.addRejectListener(
                event ->
                        onConnect.accept(
                                () -> connections.connectTyped(name, secret, base, address)));
        dialog.open();
    }

    private void openProfilesFolder() {
        try {
            FolderOpener.reveal(files.profilesDirectory(), profile.getValue());
            showStatus("Открыта папка " + files.profilesDirectory(), false);
        } catch (IOException | RuntimeException exception) {
            showStatus("Не удалось открыть папку: " + Workbench.message(exception), true);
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
            // Files edited or dropped in while the app runs may still be in the old layout.
            files.migrateLegacy();
            Path selected = profile.getValue();
            List<Path> available = files.profiles();
            Path next = selected != null && available.contains(selected) ? selected : null;
            selectProfile(available, next);
            if (selected != null && next == null) fillProfile();
        } catch (IOException | RuntimeException exception) {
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
                    state.connected() ? "" : explain(state.message()),
                    state.phase() == EppConnectionService.Phase.ERROR);
        if (state.connected()) password.clear();
    }

    void error(String message) {
        busy(false);
        showStatus(explain(message), true);
    }

    /** Adds a profile-configuration diagnostic when a TLS handshake receives a non-TLS response. */
    private static String explain(String message) {
        if (message.toLowerCase(java.util.Locale.ROOT).contains("unrecognized ssl message"))
            return message
                    + "\nОтвет сервера не соответствует ожидаемому TLS-соединению. Требуется"
                    + " проверка выбранного профиля и параметров server.tls и"
                    + " server.allowPlaintextForOte.";
        return message;
    }

    private void busy(boolean busy) {
        connectButton.setEnabled(!busy);
        refresh.setEnabled(!busy);
        openFolder.setEnabled(!busy);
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
