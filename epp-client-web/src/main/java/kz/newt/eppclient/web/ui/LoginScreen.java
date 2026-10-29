package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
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
    private final ComboBox<Path> profile = new ComboBox<>("Профиль сервера");
    private final ComboBox<Path> account = new ComboBox<>("Аккаунт");
    private final Upload accountUpload;

    private final Checkbox typed = new Checkbox("Ввести логин и пароль вручную");
    private final TextField login = new TextField("Логин");
    private final PasswordField password = new PasswordField("Пароль");
    private final Checkbox saveAccount = new Checkbox("Сохранить как файл в accounts");
    private final VerticalLayout typedFields;

    private final TextField host = new TextField("Сервер");
    private final IntegerField port = new IntegerField("Порт");

    private final Checkbox autoLogin = new Checkbox("Входить автоматически при запуске");
    private final Button connectButton = new Button("Подключиться");
    private final Span status = new Span();

    LoginScreen(
            EppConnectionService connections,
            Consumer<Supplier<CompletableFuture<EppConnectionService.Status>>> onConnect) {
        this.connections = connections;
        this.files = connections.loginFiles();
        setSizeFull();
        getStyle().set("overflow", "auto");
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);

        profile.setWidthFull();
        profile.setItemLabelGenerator(LoginScreen::baseName);
        profile.addValueChangeListener(event -> describeProfile());
        account.setWidthFull();
        account.setItemLabelGenerator(this::accountLabel);
        account.addValueChangeListener(event -> describeAccount());

        accountUpload = createAccountUpload();
        accountUpload.setMaxFiles(1);
        accountUpload.setMaxFileSize(MAX_ACCOUNT_FILE_BYTES);
        accountUpload.setAcceptedFileTypes(".properties");
        accountUpload.setDropAllowed(false);
        accountUpload.setUploadButton(
                new Button("Добавить файл аккаунта…", VaadinIcon.FOLDER_OPEN.create()));
        accountUpload.addFileRejectedListener(
                event -> status.setText("Файл не принят: нужен .properties до 64 КиБ"));

        login.setWidthFull();
        login.addValueChangeListener(event -> describeAccount());
        saveAccount.addValueChangeListener(event -> describeAccount());
        password.setWidthFull();
        typedFields = new VerticalLayout(login, password, saveAccount);
        typedFields.setPadding(false);
        typedFields.setVisible(false);
        typed.addValueChangeListener(
                event -> {
                    typedFields.setVisible(event.getValue());
                    account.setEnabled(!event.getValue());
                    accountUpload.setVisible(!event.getValue());
                    describeAccount();
                });

        host.setWidthFull();
        port.setMin(1);
        port.setMax(65535);
        port.setStepButtonsVisible(false);
        HorizontalLayout address = new HorizontalLayout(host, port);
        address.setWidthFull();
        address.expand(host);
        VerticalLayout addressFields =
                new VerticalLayout(
                        new Span("Пустые поля берутся из профиля. Файл профиля не меняется."),
                        address);
        addressFields.setPadding(false);
        Details override = new Details("Другой адрес сервера для этого входа", addressFields);
        override.setWidthFull();

        connectButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        connectButton.addClickListener(event -> connect(onConnect));
        Button refresh = new Button("Обновить списки", event -> reloadPreferences());

        Span hint =
                new Span(
                        "Файлы входа лежат в "
                                + files.directory()
                                + ": accounts, profiles, tls, demoinfo. TLS подбирается по имени профиля, "
                                + "demoinfo — по имени аккаунта, иначе берётся default.properties.");
        status.getElement().setAttribute("aria-live", "polite");

        VerticalLayout card =
                new VerticalLayout(
                        VaadinIcon.KEY.create(),
                        new H2("Подключение к EPP"),
                        profile,
                        account,
                        accountUpload,
                        typed,
                        typedFields,
                        override,
                        autoLogin,
                        new HorizontalLayout(refresh, connectButton),
                        status,
                        hint);
        card.setWidthFull();
        card.setMaxWidth("40rem");
        add(card);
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
                                                                        status.setText(text);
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
            status.setText(Workbench.message(exception));
        }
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
            status.setText("login.properties не прочитан: " + Workbench.message(exception));
        }
        Path currentProfile = saved.profile() != null ? saved.profile() : profile.getValue();
        Path currentAccount = saved.account() != null ? saved.account() : account.getValue();
        select(profile, files.profiles(), currentProfile);
        select(account, files.accounts(), currentAccount);
        autoLogin.setValue(saved.autoLogin());
        describeProfile();
    }

    private static void select(ComboBox<Path> box, List<Path> items, Path preferred) {
        box.setItems(items);
        if (preferred != null && items.contains(preferred)) box.setValue(preferred);
        else if (!items.isEmpty()) box.setValue(items.getFirst());
        else box.clear();
    }

    void connecting() {
        connectButton.setEnabled(false);
        status.setText("Подключение к EPP…");
    }

    void show(EppConnectionService.Status state) {
        connectButton.setEnabled(state.phase() != EppConnectionService.Phase.CONNECTING);
        status.setText(state.connected() ? "" : state.message());
    }

    void error(String message) {
        status.setText(message);
    }
}
