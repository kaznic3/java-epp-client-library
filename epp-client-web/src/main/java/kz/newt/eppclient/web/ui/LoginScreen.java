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
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.web.desktop.FolderOpener;
import kz.newt.eppclient.web.session.AccountStore;
import kz.newt.eppclient.web.session.EppConnectionService;

/**
 * Connection form over the saved accounts in {@code accounts.sqlite}. Accounts are added and
 * deleted with explicit buttons; changes typed into the form are saved after confirmation.
 */
final class LoginScreen extends VerticalLayout {
    private final EppConnectionService connections;
    private final AccountStore accounts;
    private final Button openFolder = new Button(VaadinIcon.FOLDER_OPEN_O.create());
    private final Button exit = new Button("Завершить сеанс", VaadinIcon.POWER_OFF.create());
    private final TextField login = new TextField("Логин");
    private final PasswordField password = new PasswordField("Пароль");
    private final Select<String> account = new Select<>();
    private final Button addAccount = new Button("Добавить", VaadinIcon.PLUS.create());
    private final Button deleteAccount = new Button("Удалить", VaadinIcon.TRASH.create());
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
        accounts = connections.accounts();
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
        account.setLabel("Учётная запись");
        account.setWidthFull();
        account.setEmptySelectionAllowed(true);
        account.setEmptySelectionCaption("Не выбрана");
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
        HorizontalLayout accountRow = new HorizontalLayout(account, refresh, openFolder);
        accountRow.setWidthFull();
        accountRow.setAlignItems(Alignment.END);
        accountRow.expand(account);

        addAccount.setTooltipText("Добавить учётную запись");
        addAccount.addClickListener(event -> addAccount());
        deleteAccount.addThemeVariants(ButtonVariant.ERROR);
        deleteAccount.setTooltipText("Удалить выбранную учётную запись");
        deleteAccount.setEnabled(false);
        deleteAccount.addClickListener(event -> deleteAccount());
        Div accountActions = new Div(addAccount, deleteAccount);
        accountActions.addClassName("login-account-actions");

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
        account.getElement().setAttribute("data-required", "false");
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
                new VerticalLayout(
                        accountRow,
                        accountActions,
                        login,
                        password,
                        address,
                        autoLogin,
                        progress,
                        status);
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
            String selected = account.getValue();
            // The chosen account, unchanged: log in with it, no questions.
            if (selected != null
                    && matches(accounts.load(selected).client(), name, secret, address)) {
                connectSaved(selected, onConnect);
                return;
            }
            // The typed login is already saved with exactly these values (logins ignore case).
            String own = accounts.find(name);
            if (own != null && matches(accounts.load(own).client(), name, secret, address)) {
                selectAccount(accounts.accounts(), own);
                connectSaved(own, onConnect);
                return;
            }
            // Something differs: ask before saving. Server settings come from the saved account
            // of this login, otherwise from the chosen account or another account or template for
            // the same server; TLS settings carry over only for the same server.
            Properties base =
                    own != null
                            ? accounts.settings(own)
                            : accounts.baseFor(selected, address.host());
            confirmSave(own, base, own != null ? own : name, secret, address, onConnect);
        } catch (IOException | RuntimeException exception) {
            error(Workbench.message(exception));
        }
    }

    private void connectSaved(
            String saved,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect)
            throws IOException {
        accounts.savePreferences(saved, autoLogin.getValue());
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
                        + (plaintext
                                ? " Соединение без TLS: логин и пароль будут переданы"
                                        + " открытым текстом."
                                : ""));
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
            EppConnectionService.AddressOverride address) {
        // Logins and host names ignore case, as in accounts.sqlite and DNS.
        return config.login().equalsIgnoreCase(login)
                && config.password().equals(password)
                && config.host().equalsIgnoreCase(address.host())
                && config.port() == address.port();
    }

    private void fillAccount() {
        login.clear();
        password.clear();
        host.clear();
        port.setValue(4121);
        login.setInvalid(false);
        password.setInvalid(false);
        host.setInvalid(false);
        port.setInvalid(false);
        showStatus("", false);
        if (account.getValue() == null) return;
        try {
            EppClientConfig config = accounts.load(account.getValue()).client();
            login.setValue(config.login());
            password.setValue(config.password());
            host.setValue(config.host());
            port.setValue(config.port());
            // Saved accounts always have a password; an empty one could not be decrypted.
            if (config.password().isEmpty())
                showStatus(
                        "Сохранённый пароль недоступен: база перенесена с другого компьютера или"
                                + " от другого пользователя Windows. Введите пароль заново.",
                        true);
        } catch (IOException | RuntimeException exception) {
            showStatus(
                    "Не удалось прочитать учётную запись: " + Workbench.message(exception), true);
        }
    }

    void reloadPreferences() {
        try {
            AccountStore.Preferences saved = accounts.preferences();
            selectAccount(accounts.accounts(), saved.account());
            autoLogin.setValue(saved.autoLogin());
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

    private void selectAccount(List<String> available, String selected) {
        refreshing = true;
        try {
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

    /** Adds a settings diagnostic when a TLS handshake receives a non-TLS response. */
    private static String explain(String message) {
        if (message.toLowerCase(java.util.Locale.ROOT).contains("unrecognized ssl message"))
            return message
                    + "\nОтвет сервера не соответствует ожидаемому TLS-соединению. Для тестового"
                    + " сервера без TLS добавьте учётную запись со снятым флажком «TLS-соединение».";
        return message;
    }

    private void busy(boolean busy) {
        connectButton.setEnabled(!busy);
        refresh.setEnabled(!busy);
        openFolder.setEnabled(!busy);
        addAccount.setEnabled(!busy);
        deleteAccount.setEnabled(!busy && account.getValue() != null);
        login.setEnabled(!busy);
        password.setEnabled(!busy);
        account.setEnabled(!busy);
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
