package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.card.CardVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.component.upload.UploadVariant;
import com.vaadin.flow.server.streams.UploadHandler;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.LoginFiles;

/**
 * Login card shown until an EPP session exists. The account changes often and is chosen here; the
 * server profile is chosen from profiles/. TLS and demoinfo follow the chosen files automatically.
 */
final class LoginScreen extends VerticalLayout {
    private static final int MAX_ACCOUNT_FILE_BYTES = 64 * 1024;

    private final EppConnectionService connections;
    private final LoginFiles files;
    private final Select<Path> profile = new Select<>();
    private final Select<Path> account = new Select<>();
    private final Upload accountUpload;

    private final Checkbox typed = new Checkbox("Ввести логин и пароль вручную");
    private final TextField login = new TextField("Логин");
    private final PasswordField password = new PasswordField("Пароль");
    private final Checkbox saveAccount = new Checkbox("Сохранить как файл в accounts");
    private final FormLayout typedFields = Ui.form();

    private final TextField host = new TextField("Сервер");
    private final IntegerField port = new IntegerField("Порт");

    private final Checkbox autoLogin = new Checkbox("Входить автоматически при запуске");
    private final Button connectButton = new Button("Подключиться", VaadinIcon.SIGN_IN.create());
    private final ProgressBar progress = new ProgressBar();
    private final Span status = Ui.secondary(new Span());

    LoginScreen(
            EppConnectionService connections,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        this.connections = connections;
        this.files = connections.loginFiles();
        setSizeFull();
        getStyle().set("overflow", "auto").set("scrollbar-width", "thin");
        setAlignItems(Alignment.CENTER);

        profile.setLabel("Профиль сервера");
        profile.setWidthFull();
        profile.setItemLabelGenerator(LoginScreen::baseName);
        profile.setRenderer(Ui.twoLines(LoginScreen::baseName, this::profileAddress));
        profile.addValueChangeListener(event -> describeProfile());
        account.setLabel("Аккаунт");
        account.setWidthFull();
        account.setItemLabelGenerator(this::accountLabel);
        account.setRenderer(Ui.twoLines(this::accountLabel, files::relative));
        account.addValueChangeListener(event -> describeAccount());

        accountUpload = createAccountUpload();
        accountUpload.setMaxFiles(1);
        accountUpload.setMaxFileSize(MAX_ACCOUNT_FILE_BYTES);
        accountUpload.setAcceptedFileTypes(".properties");
        accountUpload.setDropAllowed(false);
        accountUpload.addThemeVariants(UploadVariant.AURA_NO_BORDER);
        Button uploadButton =
                new Button("Добавить файл аккаунта…", VaadinIcon.FOLDER_OPEN.create());
        uploadButton.addThemeVariants(ButtonVariant.TERTIARY);
        accountUpload.setUploadButton(uploadButton);
        accountUpload.addFileRejectedListener(
                event -> showStatus("Файл не принят: нужен .properties до 64 КиБ", true));

        login.addValueChangeListener(event -> describeAccount());
        saveAccount.addValueChangeListener(event -> describeAccount());
        typedFields.add(login, password);
        typedFields.add(saveAccount, 2);
        typedFields.setVisible(false);
        typed.addValueChangeListener(
                event -> {
                    typedFields.setVisible(event.getValue());
                    account.setEnabled(!event.getValue());
                    accountUpload.setVisible(!event.getValue());
                    describeAccount();
                });

        port.setMin(1);
        port.setMax(65535);
        port.setStepButtonsVisible(false);
        FormLayout address = Ui.form();
        address.add(
                Ui.secondary(new Span("Пустые поля берутся из профиля. Файл профиля не меняется.")),
                2);
        address.add(host, port);
        Details override = new Details("Другой адрес сервера для этого входа", address);
        override.setWidthFull();

        connectButton.addThemeVariants(ButtonVariant.PRIMARY);
        connectButton.addClickListener(event -> connect(onConnect));
        Button refresh =
                new Button(
                        "Обновить списки",
                        VaadinIcon.REFRESH.create(),
                        event -> reloadPreferences());
        refresh.addThemeVariants(ButtonVariant.TERTIARY);

        progress.setIndeterminate(true);
        progress.setVisible(false);
        status.getElement().setAttribute("aria-live", "polite");

        VerticalLayout fields =
                new VerticalLayout(
                        profile,
                        account,
                        accountUpload,
                        typed,
                        typedFields,
                        override,
                        autoLogin,
                        progress,
                        status);
        fields.setPadding(false);

        Icon key = VaadinIcon.KEY.create();
        key.setColor("var(--aura-accent-text-color)");
        Card card = new Card();
        card.addThemeVariants(CardVariant.ELEVATED);
        card.setHeaderPrefix(key);
        card.setTitle("Подключение к EPP");
        card.setSubtitle("Профиль сервера и аккаунт регистратора");
        card.add(fields);
        card.addToFooter(refresh, connectButton);
        card.setWidthFull();
        card.setMaxWidth("38rem");

        Span hint =
                Ui.secondary(
                        new Span(
                                "Файлы входа лежат в "
                                        + files.directory()
                                        + ": accounts, profiles, tls, demoinfo. TLS подбирается по имени"
                                        + " профиля, demoinfo — по имени аккаунта, иначе берётся"
                                        + " default.properties."));
        hint.setMaxWidth("38rem");
        // Auto margins centre the card vertically but, unlike centred content, never push its
        // top out of reach when the window is too low for the whole card.
        card.getStyle().set("margin-top", "auto");
        hint.getStyle().set("margin-bottom", "auto");
        add(card, hint);
        reloadPreferences();
    }

    private Upload createAccountUpload() {
        Upload[] upload = new Upload[1];
        upload[0] =
                new Upload(
                        UploadHandler.inMemory(
                                (metadata, bytes) -> {
                                    String message;
                                    Path imported = null;
                                    try {
                                        imported = files.importAccount(metadata.fileName(), bytes);
                                        message = "Добавлен аккаунт " + imported.getFileName();
                                    } catch (IOException | RuntimeException exception) {
                                        message = "Файл не принят: " + Workbench.message(exception);
                                    }
                                    Path selected = imported;
                                    String text = message;
                                    getUI().ifPresent(
                                                    ui ->
                                                            ui.access(
                                                                    () -> {
                                                                        upload[0].clearFileList();
                                                                        if (selected != null) {
                                                                            account.setItems(
                                                                                    files
                                                                                            .accounts());
                                                                            account.setValue(
                                                                                    selected);
                                                                        }
                                                                        showStatus(
                                                                                text,
                                                                                selected == null);
                                                                    }));
                                }));
        return upload[0];
    }

    private void connect(
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        EppConnectionService.AddressOverride address =
                new EppConnectionService.AddressOverride(host.getValue(), port.getValue());
        try {
            if (!typed.getValue()) {
                LoginFiles.Selection selection =
                        files.select(account.getValue(), profile.getValue());
                files.savePreferences(
                        selection.account(), selection.profile(), autoLogin.getValue());
                onConnect.accept(() -> connections.connect(selection, address));
                return;
            }
            String name = login.getValue().trim();
            String secret = password.getValue();
            if (name.isEmpty() || secret.isEmpty())
                throw new IllegalArgumentException("Укажите логин и пароль");
            if (saveAccount.getValue()) {
                Path saved = files.saveAccount(name, secret);
                LoginFiles.Selection selection = files.select(saved, profile.getValue());
                files.savePreferences(saved, selection.profile(), autoLogin.getValue());
                password.clear();
                typed.setValue(false);
                account.setItems(files.accounts());
                account.setValue(saved);
                onConnect.accept(() -> connections.connect(selection, address));
                return;
            }
            LoginFiles.Selection selection = files.typed(name, profile.getValue());
            files.savePreferences(null, selection.profile(), false);
            password.clear();
            onConnect.accept(() -> connections.connectTyped(name, secret, selection, address));
        } catch (IOException | RuntimeException exception) {
            showStatus(Workbench.message(exception), true);
        }
    }

    /** Host and port of a profile for its line in the list. */
    private String profileAddress(Path file) {
        Properties values = files.profileValues(file);
        String host = values.getProperty("server.host", "").trim();
        return host.isEmpty()
                ? "сервер не указан"
                : host + ":" + values.getProperty("server.port", "700").trim();
    }

    private void describeProfile() {
        Path selected = profile.getValue();
        if (selected == null) {
            profile.setHelperText("Нет файлов в папке profiles");
            host.setPlaceholder("");
            port.setPlaceholder("");
            return;
        }
        Properties values = files.profileValues(selected);
        Path tls = files.tlsFor(selected);
        Properties security = tls == null ? new Properties() : files.profileValues(tls);
        String host = values.getProperty("server.host", "").trim();
        String port = values.getProperty("server.port", "700").trim();
        boolean encrypted =
                !"false".equalsIgnoreCase(security.getProperty("server.tls", "true").trim());
        profile.setHelperText(
                (host.isEmpty() ? "сервер не указан" : host + ":" + port)
                        + " · версия "
                        + values.getProperty("server.profile", "по умолчанию").trim()
                        + " · "
                        + (encrypted ? "TLS" : "без TLS")
                        + (tls == null ? " (файла в tls нет)" : " (" + files.relative(tls) + ")"));
        this.host.setPlaceholder(host);
        this.port.setPlaceholder(port);
        describeAccount();
    }

    private void describeAccount() {
        Path demoinfo =
                typed.getValue()
                        ? files.demoinfoFor(login.getValue().trim() + ".properties")
                        : account.getValue() == null
                                ? null
                                : files.demoinfoFor(account.getValue().getFileName().toString());
        String forms =
                demoinfo == null
                        ? "Данные форм не заданы"
                        : "Данные форм: " + files.relative(demoinfo);
        account.setHelperText(
                files.accounts().isEmpty() ? "Нет файлов в папке accounts. " + forms : forms);
        autoLogin.setEnabled(!typed.getValue() || saveAccount.getValue());
    }

    private String accountLabel(Path file) {
        String name = baseName(file);
        String stored = files.login(file);
        return stored.isEmpty() || stored.equals(name) ? name : stored + " (" + name + ")";
    }

    private static String baseName(Path file) {
        return file.getFileName().toString().replaceFirst("(?i)\\.properties$", "");
    }

    /** Re-reads the folders and the last choice from login.properties. */
    void reloadPreferences() {
        LoginFiles.Preferences saved = new LoginFiles.Preferences(null, null, false);
        try {
            saved = files.preferences();
        } catch (IOException | RuntimeException exception) {
            showStatus("login.properties не прочитан: " + Workbench.message(exception), true);
        }
        Path currentProfile = saved.profile() != null ? saved.profile() : profile.getValue();
        Path currentAccount = saved.account() != null ? saved.account() : account.getValue();
        select(profile, files.profiles(), currentProfile);
        select(account, files.accounts(), currentAccount);
        autoLogin.setValue(saved.autoLogin());
        describeProfile();
    }

    private static void select(Select<Path> box, List<Path> items, Path preferred) {
        box.setItems(items);
        if (preferred != null && items.contains(preferred)) box.setValue(preferred);
        else if (!items.isEmpty()) box.setValue(items.getFirst());
        else box.clear();
    }

    void connecting() {
        connectButton.setEnabled(false);
        progress.setVisible(true);
        showStatus("Подключение к EPP…", false);
    }

    void show(EppConnectionService.Status state) {
        boolean connecting = state.phase() == EppConnectionService.Phase.CONNECTING;
        connectButton.setEnabled(!connecting);
        progress.setVisible(connecting);
        showStatus(
                state.connected() ? "" : state.message(),
                state.phase() == EppConnectionService.Phase.ERROR);
    }

    void error(String message) {
        progress.setVisible(false);
        showStatus(message, true);
    }

    private void showStatus(String text, boolean alert) {
        status.setText(text);
        Ui.alert(status, alert);
    }
}
