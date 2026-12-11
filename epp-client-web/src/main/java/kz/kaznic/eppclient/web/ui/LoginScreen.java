package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.listbox.ListBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.textfield.Autocomplete;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kz.kaznic.eppclient.EppClientConfig;
import kz.kaznic.eppclient.web.desktop.FolderOpener;
import kz.kaznic.eppclient.web.session.AccountStore;
import kz.kaznic.eppclient.web.session.CadesTimestamp;
import kz.kaznic.eppclient.web.session.EppConnectionService;

/**
 * Connection form over the saved accounts in {@code accounts.sqlite}. Accounts are added and
 * deleted with explicit buttons; changes typed into the form are saved after confirmation. The
 * saved password stays on the server: for a chosen account the password field is left empty and the
 * stored password applies until another one is typed.
 */
final class LoginScreen extends VerticalLayout {
    private final EppConnectionService connections;
    private final AccountStore accounts;
    private final Button openFolder = new Button(VaadinIcon.FOLDER_OPEN_O.create());
    private final Button exit = new Button("Закрыть приложение", VaadinIcon.POWER_OFF.create());
    private final TextField accountName = new TextField("Имя учётной записи");
    private final TextField login = new TextField("Логин");
    private final PasswordField password = new PasswordField("Пароль");
    private final ListBox<String> account = new ListBox<>();
    private final Button addAccount = new Button("Добавить", VaadinIcon.PLUS.create());
    private final Button deleteAccount = new Button("Удалить", VaadinIcon.TRASH.create());
    private final Button saveAccount = new Button("Сохранить", VaadinIcon.CHECK.create());
    private final TextField host = new TextField("Сервер");
    private final IntegerField port = new IntegerField("Порт");
    private final Checkbox tls = new Checkbox("TLS-соединение");
    private final Button connectButton = new Button("Войти", VaadinIcon.SIGN_IN.create());
    private final Button refresh = new Button(VaadinIcon.REFRESH.create());
    private final ProgressBar progress = new ProgressBar();
    private final Span status = Ui.secondary(new Span());
    private boolean refreshing;

    /** Display names of the saved accounts by login. */
    private Map<String, String> names = Map.of();

    /** Login of the chosen account whose saved password applies while the field is empty. */
    private String savedLogin;

    LoginScreen(
            EppConnectionService connections,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect,
            Runnable onExit) {
        this.connections = connections;
        accounts = connections.accounts();
        setSizeFull();
        addClassName("login-screen");
        setAlignItems(Alignment.CENTER);
        getStyle().set("overflow", "auto").set("scrollbar-width", "thin");

        login.setWidthFull();
        login.setPrefixComponent(VaadinIcon.USER.create());
        login.setAutofocus(true);
        // Registry credentials are not offered to the password manager of the browser.
        login.setAutocomplete(Autocomplete.OFF);
        login.addValueChangeListener(event -> showSavedPassword());
        password.setWidthFull();
        password.setPrefixComponent(VaadinIcon.LOCK.create());
        password.setAutocomplete(Autocomplete.OFF);
        password.addValueChangeListener(event -> showSavedPassword());
        account.setWidthFull();
        account.addClassName("login-accounts");
        // A double click on an account logs in with it: the first click has already chosen it.
        account.getElement()
                .addEventListener(
                        "dblclick",
                        event -> {
                            if (account.getValue() != null && connectButton.isEnabled())
                                connect(onConnect);
                        });
        account.setRenderer(new ComponentRenderer<>(this::accountItem));
        accountName.setWidthFull();
        accountName.setPrefixComponent(VaadinIcon.TAG.create());
        accountName.setAutocomplete(Autocomplete.OFF);
        Ui.requirement(accountName, true);
        account.getElement().setAttribute("aria-label", "Учётная запись");
        account.addValueChangeListener(
                event -> {
                    deleteAccount.setEnabled(event.getValue() != null);
                    if (!refreshing) fillAccount();
                });
        refresh.addThemeVariants(ButtonVariant.TERTIARY);
        refresh.setAriaLabel("Обновить список");
        refresh.setTooltipText("Обновить список и импортировать файлы .properties из profiles");
        refresh.addClickListener(event -> refreshAccounts());
        openFolder.addThemeVariants(ButtonVariant.TERTIARY);
        openFolder.setAriaLabel("Открыть папку настроек");
        openFolder.setTooltipText("Открыть папку с " + AccountStore.DATABASE + " в Проводнике");
        openFolder.addClickListener(event -> openSettingsFolder());
        Span accountTitle = new Span("Учётная запись");
        accountTitle.addClassName("login-accounts-title");
        HorizontalLayout accountHeader = new HorizontalLayout(accountTitle, refresh, openFolder);
        accountHeader.setWidthFull();
        accountHeader.setPadding(false);
        accountHeader.setAlignItems(Alignment.CENTER);
        accountHeader.expand(accountTitle);

        addAccount.setTooltipText("Добавить учётную запись");
        addAccount.addClickListener(event -> addAccount());
        deleteAccount.addThemeVariants(ButtonVariant.ERROR);
        deleteAccount.setTooltipText("Удалить выбранную учётную запись");
        deleteAccount.setEnabled(false);
        deleteAccount.addClickListener(event -> deleteAccount());
        saveAccount.setTooltipText("Сохранить введённые логин, пароль и сервер без входа");
        saveAccount.addClickListener(event -> saveAccount());
        Div accountActions = new Div(addAccount, deleteAccount, saveAccount);
        accountActions.addClassName("login-account-actions");

        host.setWidthFull();
        host.setPrefixComponent(VaadinIcon.SERVER.create());

        port.setValue(AccountStore.DEFAULT_PORT);
        port.setMin(1);
        port.setMax(65535);
        port.setStepButtonsVisible(false);
        port.setWidth("7rem");
        port.setMinWidth("6rem");
        Div address = new Div(host, port);
        address.addClassName("login-address");
        for (var field : new com.vaadin.flow.component.Component[] {login, password, host, port})
            Ui.requirement(field, true);
        tls.getElement().setAttribute("data-required", "false");
        tls.setTooltipText("Без TLS — только для тестового сервера (OT&E)");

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

        // Left: the list of saved accounts with its buttons; right: the form of the chosen one.
        Div accountPanel = new Div(accountHeader, account, accountActions);
        accountPanel.addClassName("login-account-panel");
        VerticalLayout fields =
                new VerticalLayout(accountName, login, password, address, tls, progress, status);
        fields.setPadding(false);
        fields.setSpacing(false);
        fields.addClassName("login-fields");
        VerticalLayout form = new VerticalLayout(fields, connectButton, exit);
        form.setPadding(false);
        form.setSpacing(false);
        form.addClassName("login-form");
        Div body = new Div(accountPanel, form);
        body.addClassName("login-body");
        exit.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.ERROR);
        exit.getIcon().getElement().getStyle().set("width", "1.5rem").set("height", "1.5rem");
        exit.addClassName("login-exit");
        exit.setTooltipText("Закрыть приложение EPP Client");
        exit.addClickListener(event -> onExit.run());
        VerticalLayout card = new VerticalLayout(new H2("EPP Клиент - Менеджер сеансов"), body);
        card.addClassName("login-card");
        card.setSpacing(false);
        add(card);
        reloadPreferences();
    }

    /** Marks the invalid fields; true when login, password, server and port are all usable. */
    private boolean validateForm() {
        accountName.setInvalid(accountName.getValue().isBlank());
        accountName.setErrorMessage("Требуется имя учётной записи");
        login.setInvalid(login.getValue().isBlank());
        login.setErrorMessage("Требуется логин");
        password.setInvalid(password.isEmpty() && !savedPasswordApplies());
        password.setErrorMessage("Требуется пароль");
        host.setInvalid(host.getValue().isBlank());
        host.setErrorMessage("Требуется адрес сервера");
        port.setInvalid(port.getValue() == null || port.getValue() < 1 || port.getValue() > 65535);
        port.setErrorMessage("Допустимый диапазон порта: 1–65535");
        return !(accountName.isInvalid()
                || login.isInvalid()
                || password.isInvalid()
                || host.isInvalid()
                || port.isInvalid());
    }

    /**
     * Server settings for the typed address with TLS as the checkbox says. Other TLS settings carry
     * over only for the same server (see {@link AccountStore#forHost}).
     */
    private Properties formBase(Properties base, String server) {
        Properties copy;
        if (base == null) {
            copy = new Properties();
            copy.setProperty("server.profile", "v1");
        } else {
            copy = AccountStore.forHost(base, server);
        }
        copy.setProperty("server.host", server);
        AccountStore.tls(copy, tls.getValue());
        return copy;
    }

    /** Saves the form as an account without connecting; the same login is updated in place. */
    private void saveAccount() {
        if (!validateForm()) return;
        String name = login.getValue().trim();
        String server = host.getValue().trim();
        try {
            String selected = account.getValue();
            EppClientConfig chosen = selected != null ? accounts.load(selected).client() : null;
            String secret =
                    chosen != null && savedPasswordApplies()
                            ? chosen.password()
                            : password.getValue();
            if (secret.isEmpty()) {
                password.setInvalid(true);
                return;
            }
            String own = accounts.find(name);
            Properties base =
                    formBase(
                            own != null
                                    ? accounts.settings(own)
                                    : accounts.baseFor(selected, server),
                            server);
            Properties values =
                    AccountStore.configure(
                            base, accountName.getValue(), name, secret, server, port.getValue());
            String saved = accounts.save(values);
            reselect(saved);
            boolean plaintext = !AccountStore.tls(values);
            showStatus(
                    "Учётная запись "
                            + saved
                            + " сохранена"
                            + (plaintext ? ". " + plaintextWarning(server) : ""),
                    plaintext);
        } catch (IOException | RuntimeException exception) {
            showStatus("Не удалось сохранить: " + Workbench.message(exception), true);
        }
    }

    private void connect(
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        if (!validateForm()) return;

        String name = login.getValue().trim();
        EppConnectionService.AddressOverride address =
                new EppConnectionService.AddressOverride(host.getValue().trim(), port.getValue());
        try {
            String selected = account.getValue();
            EppClientConfig chosen = selected != null ? accounts.load(selected).client() : null;
            // An empty field stands for the saved password of the chosen account. It is read here,
            // on the server, and never filled into the browser.
            String secret =
                    chosen != null && savedPasswordApplies()
                            ? chosen.password()
                            : password.getValue();
            if (secret.isEmpty()) {
                password.setInvalid(true);
                return;
            }
            // The chosen account, unchanged: log in with it, no questions.
            if (chosen != null && matches(chosen, name, secret, address, tls.getValue())) {
                connectSaved(selected, onConnect);
                return;
            }
            // The typed login is already saved with exactly these values (logins ignore case).
            String own = accounts.find(name);
            if (own != null
                    && matches(
                            accounts.load(own).client(), name, secret, address, tls.getValue())) {
                selectAccount(accounts.accounts(), own);
                connectSaved(own, onConnect);
                return;
            }
            // Something differs: ask before saving. Server settings come from the saved account
            // of this login, otherwise from the chosen account or another account or template for
            // the same server; TLS settings carry over only for the same server.
            Properties base =
                    formBase(
                            own != null
                                    ? accounts.settings(own)
                                    : accounts.baseFor(selected, address.host()),
                            address.host());
            confirmSave(own, base, own != null ? own : name, secret, address, onConnect);
        } catch (IOException | RuntimeException exception) {
            error(Workbench.message(exception));
        }
    }

    private void connectSaved(
            String saved,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect)
            throws IOException {
        accounts.savePreferences(saved);
        onConnect.accept(
                () -> connections.connect(saved, EppConnectionService.AddressOverride.NONE));
    }

    private void confirmSave(
            String own,
            Properties base,
            String name,
            String secret,
            EppConnectionService.AddressOverride address,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        boolean plaintext =
                !AccountStore.tls(
                        AccountStore.configure(base, name, secret, address.host(), address.port()));
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Сохранить учётную запись?");
        dialog.setText(
                (own != null
                                ? "Пароль или сервер отличаются от сохранённых для "
                                        + own
                                        + ". Обновить?"
                                : "Учётная запись "
                                        + name
                                        + " будет добавлена: сервер, порт, логин и пароль.")
                        + (plaintext ? " " + plaintextWarning(address.host()) : ""));
        dialog.setConfirmText("Сохранить и войти");
        dialog.setRejectable(true);
        dialog.setRejectText("Войти без сохранения");
        dialog.setCancelable(true);
        dialog.setCancelText("Отмена");
        dialog.addConfirmListener(
                event -> {
                    try {
                        String saved =
                                accounts.save(
                                        AccountStore.configure(
                                                base,
                                                accountName.getValue(),
                                                name,
                                                secret,
                                                address.host(),
                                                address.port()));
                        selectAccount(accounts.accounts(), saved);
                        connectSaved(saved, onConnect);
                    } catch (IOException | RuntimeException exception) {
                        error(
                                "Не удалось сохранить учётную запись: "
                                        + Workbench.message(exception));
                    }
                });
        dialog.addRejectListener(
                event ->
                        onConnect.accept(
                                () -> connections.connectTyped(name, secret, base, address)));
        dialog.open();
    }

    private void addAccount() {
        try {
            String selected = account.getValue();
            Properties base = selected != null ? accounts.settings(selected) : accounts.template();
            new AccountDialog(
                            accounts,
                            base,
                            saved -> {
                                reselect(saved);
                                showStatus("Учётная запись " + saved + " добавлена", false);
                            })
                    .open();
        } catch (IOException | RuntimeException exception) {
            showStatus(Workbench.message(exception), true);
        }
    }

    private void deleteAccount() {
        String selected = account.getValue();
        if (selected == null) return;
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Удалить учётную запись?");
        dialog.setText(
                "Логин "
                        + selected
                        + ", пароль и настройки сервера будут удалены из "
                        + AccountStore.DATABASE
                        + ". Восстановить их будет нельзя.");
        dialog.setConfirmText("Удалить");
        dialog.setConfirmButtonTheme("error primary");
        dialog.setCancelable(true);
        dialog.setCancelText("Отмена");
        dialog.addConfirmListener(
                event -> {
                    try {
                        accounts.delete(selected);
                        reselect(null);
                        showStatus("Учётная запись " + selected + " удалена", false);
                    } catch (IOException | RuntimeException exception) {
                        showStatus("Не удалось удалить: " + Workbench.message(exception), true);
                    }
                });
        dialog.open();
    }

    private void reselect(String selected) {
        try {
            selectAccount(accounts.accounts(), selected);
            fillAccount();
        } catch (IOException | RuntimeException exception) {
            showStatus(Workbench.message(exception), true);
        }
    }

    private void openSettingsFolder() {
        try {
            FolderOpener.reveal(accounts.directory(), accounts.database());
            showStatus("Открыта папка " + accounts.directory(), false);
        } catch (IOException | RuntimeException exception) {
            showStatus("Не удалось открыть папку: " + Workbench.message(exception), true);
        }
    }

    private static boolean matches(
            EppClientConfig config,
            String login,
            String password,
            EppConnectionService.AddressOverride address,
            boolean tls) {
        // Logins and host names ignore case, as in accounts.sqlite and DNS.
        return config.tls() == tls
                && config.login().equalsIgnoreCase(login)
                && config.password().equals(password)
                && config.host().equalsIgnoreCase(address.host())
                && config.port() == address.port();
    }

    private void fillAccount() {
        savedLogin = null;
        accountName.clear();
        login.clear();
        password.clear();
        host.clear();
        port.setValue(AccountStore.DEFAULT_PORT);
        tls.setValue(false);
        accountName.setInvalid(false);
        login.setInvalid(false);
        password.setInvalid(false);
        host.setInvalid(false);
        port.setInvalid(false);
        showStatus("", false);
        try {
            if (account.getValue() == null) return;
            EppClientConfig config = accounts.load(account.getValue()).client();
            // The saved password is not sent to the browser: the empty field stands for it.
            if (!config.password().isEmpty()) savedLogin = config.login();
            // An account saved without a name shows its login as the name.
            accountName.setValue(names.getOrDefault(account.getValue(), config.login()));
            login.setValue(config.login());
            host.setValue(config.host());
            port.setValue(config.port());
            tls.setValue(config.tls());
            // Saved accounts always have a password; an empty one could not be decrypted.
            if (config.password().isEmpty())
                showStatus(
                        "Сохранённый пароль недоступен: база перенесена с другого компьютера или"
                                + " от другого пользователя Windows. Введите пароль заново.",
                        true);
        } catch (IOException | RuntimeException exception) {
            showStatus(
                    "Не удалось прочитать учётную запись: " + Workbench.message(exception), true);
        } finally {
            showSavedPassword();
        }
    }

    /** The field is empty and the login is still the one of the chosen account. */
    private boolean savedPasswordApplies() {
        return savedLogin != null
                && password.isEmpty()
                && savedLogin.equalsIgnoreCase(login.getValue().trim());
    }

    /**
     * Marks an empty password field that stands for the saved password: a placeholder instead of a
     * required field, and no reveal button, since the browser holds nothing to reveal.
     */
    private void showSavedPassword() {
        boolean saved = savedLogin != null && savedLogin.equalsIgnoreCase(login.getValue().trim());
        password.setPlaceholder(saved ? "Сохранённый пароль" : "");
        password.setRevealButtonVisible(!(saved && password.isEmpty()));
        Ui.requirement(password, !saved);
    }

    void reloadPreferences() {
        try {
            AccountStore.Preferences saved = accounts.preferences();
            selectAccount(accounts.accounts(), saved.account());
            fillAccount();
        } catch (IOException | RuntimeException exception) {
            showStatus("Не удалось прочитать настройки: " + Workbench.message(exception), true);
        }
    }

    private void refreshAccounts() {
        try {
            int imported = accounts.importFiles();
            String selected = account.getValue();
            List<String> available = accounts.accounts();
            String next = selected != null && available.contains(selected) ? selected : null;
            selectAccount(available, next);
            if (selected != null && next == null) fillAccount();
            if (imported > 0) showStatus("Импортировано учётных записей: " + imported, false);
        } catch (IOException | RuntimeException exception) {
            showStatus(Workbench.message(exception), true);
        }
    }

    /** List entry: the display name with the login below it, or the login alone. */
    private Div accountItem(String saved) {
        String name = names.get(saved);
        Div item = new Div();
        if (name == null) {
            item.setText(saved);
        } else {
            item.add(new Span(name));
            Span sub = Ui.secondary(new Span(saved));
            sub.getStyle().set("display", "block").set("font-size", "var(--epp-fs-mono)");
            item.add(sub);
        }
        return item;
    }

    private void selectAccount(List<String> available, String selected) {
        refreshing = true;
        try {
            try {
                names = accounts.names();
            } catch (IOException unreadable) {
                names = Map.of(); // the list then shows plain logins
            }
            account.setItems(available);
            if (selected != null && available.contains(selected)) account.setValue(selected);
            else account.clear();
            deleteAccount.setEnabled(account.getValue() != null);
        } finally {
            refreshing = false;
        }
    }

    void connecting() {
        busy(true);
        showStatus("Подключение…", false);
    }

    void show(EppConnectionService.Status state) {
        show(state, "");
    }

    /**
     * Shows the session state; {@code lastReply} adds the code and message of the reply or failure
     * that ended the previous session.
     */
    void show(EppConnectionService.Status state, String lastReply) {
        busy(state.phase() == EppConnectionService.Phase.CONNECTING);
        String note = lastReply == null ? "" : lastReply.strip();
        if (state.connected() || !state.message().isBlank() || !note.isEmpty()) {
            String text = state.message().isBlank() ? "" : explain(state.message());
            if (!note.isEmpty() && state.phase() != EppConnectionService.Phase.CONNECTING)
                text = text.isEmpty() ? note : text + "\n" + note;
            showStatus(
                    state.connected() ? "" : text,
                    state.phase() == EppConnectionService.Phase.ERROR || !note.isEmpty());
        }
        if (state.connected()) password.clear();
    }

    void error(String message) {
        busy(false);
        showStatus(explain(message), true);
    }

    /**
     * Adds a settings diagnostic when a TLS handshake receives a non-TLS response. Switching TLS
     * off is suggested only for a test (OT&amp;E) server: from a production server such a response
     * may mean that the connection is intercepted.
     */
    private String explain(String message) {
        if (!message.toLowerCase(Locale.ROOT).contains("unrecognized ssl message")) return message;
        if (CadesTimestamp.testCertificates(host.getValue()))
            return message
                    + "\nОтвет сервера не соответствует ожидаемому TLS-соединению. Для тестового"
                    + " сервера без TLS добавьте учётную запись со снятым флажком «TLS-соединение».";
        return message
                + "\nОтвет сервера не соответствует ожидаемому TLS-соединению. Требуется проверить"
                + " адрес и порт сервера. Рабочий сервер реестра принимает только TLS-соединения:"
                + " ответ без TLS может означать перехват соединения.";
    }

    /**
     * Cleartext warning for an account without TLS. For a server that is not a known test
     * (OT&amp;E) server it adds that the production registry accepts TLS only.
     */
    static String plaintextWarning(String server) {
        String warning = "Соединение без TLS: логин и пароль будут переданы открытым текстом.";
        if (CadesTimestamp.testCertificates(server)) return warning;
        return warning
                + " Сервер "
                + (server == null ? "" : server.trim())
                + " не относится к тестовым (OT&E): рабочий сервер реестра принимает только"
                + " TLS-соединения, ответ без TLS может означать перехват соединения.";
    }

    private void busy(boolean busy) {
        connectButton.setEnabled(!busy);
        refresh.setEnabled(!busy);
        openFolder.setEnabled(!busy);
        addAccount.setEnabled(!busy);
        saveAccount.setEnabled(!busy);
        deleteAccount.setEnabled(!busy && account.getValue() != null);
        login.setEnabled(!busy);
        password.setEnabled(!busy);
        account.setEnabled(!busy);
        host.setEnabled(!busy);
        port.setEnabled(!busy);
        tls.setEnabled(!busy);
        accountName.setEnabled(!busy);
        progress.setVisible(busy);
    }

    private void showStatus(String text, boolean alert) {
        status.setText(text);
        status.setVisible(!text.isBlank());
        Ui.alert(status, alert);
    }
}
