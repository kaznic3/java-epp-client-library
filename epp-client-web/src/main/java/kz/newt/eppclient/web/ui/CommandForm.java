package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.server.streams.UploadHandler;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.AccountInfo;
import kz.newt.eppclient.kaznic.v2026.DetachedSignature;
import kz.newt.eppclient.kaznic.v2026.DigitalSignature;
import kz.newt.eppclient.kaznic.v2026.Transliterator;

/**
 * Middle panel: command pills of the selected group, the fields of the selected command and the OK
 * footer. It knows which inputs a command needs but never talks to the server.
 */
final class CommandForm extends VerticalLayout {
    private static final String SIGNATURE_PROMPT =
            "Загрузите CMS-файл (DER, PEM или Base64; до 1 МиБ)";

    private final Runnable onChange;
    private final BooleanSupplier connected;

    private final H3 title = new H3("Домен");
    private final Span subtitle = new Span("Форма");
    private final FlexLayout pills = new FlexLayout();
    private final Map<String, Button> pillButtons = new LinkedHashMap<>();
    private final TextField identifier = new TextField("Имя домена");
    private final TextField addStatus = new TextField("Добавить статусы (через запятую)");
    private final TextField removeStatus = new TextField("Снять статусы (через запятую)");
    private final TextField currentExpiration = new TextField("Текущий exDate (YYYY-MM-DD)");
    private final TextField years = new TextField("Период в годах");
    private final Select<TransferAction> transferAction = new Select<>();
    private final Select<DomainInfo.Hosts> infoHosts = new Select<>();
    private final PasswordField authInfo = new PasswordField("authInfo домена");
    private final TextField transferAuthRoid =
            new TextField("ROID прежнего владельца authInfo (необязательно)");
    private final CheckboxGroup<AccountInfo.Item> accountItems = new CheckboxGroup<>();
    private final DomainMutationForm domainMutationForm = new DomainMutationForm(this::changed);
    private final ContactMutationForm contactMutationForm = new ContactMutationForm(this::changed);
    private final TextField hostIpv4 = new TextField("IPv4 при создании (через запятую)");
    private final TextField hostIpv6 = new TextField("IPv6 при создании (через запятую)");
    private final TextField hostAddIpv4 = new TextField("Добавить IPv4 (через запятую)");
    private final TextField hostAddIpv6 = new TextField("Добавить IPv6 (через запятую)");
    private final TextField hostRemoveIpv4 = new TextField("Снять IPv4 (через запятую)");
    private final TextField hostRemoveIpv6 = new TextField("Снять IPv6 (через запятую)");
    private final TextField hostNewName = new TextField("Новое имя хоста");
    private final PasswordField newPassword = new PasswordField("Новый пароль (6–16 символов)");
    private final PasswordField confirmPassword = new PasswordField("Повторите новый пароль");
    private final TextArea transliterationInput = new TextArea("Текст для транслитерации");
    private final TextArea transliterationResult = new TextArea("Результат");
    private final Select<String> rdapType = new Select<>();
    private final TextField rdapBaseUrl = new TextField("RDAP base URL (HTTPS; пусто = IANA)");
    private final Select<DigitalSignature.SignerRole> signatureSigner = new Select<>();
    private final Upload signatureUpload = createSignatureUpload();
    private final Span signatureInfo = new Span(SIGNATURE_PROMPT);
    private final Span hint = new Span();
    private final Span note = new Span();
    private final Button send = new Button("OK");
    private final Button prepareAgain = new Button("Новый запрос");

    private String group = "domain";
    private String operation = "check";
    private boolean changing;
    private Map<String, String> defaults = Map.of();
    private String signatureCms = "";
    private volatile long signatureUploadVersion;
    private volatile String signatureUploadName;
    private volatile long signatureUploadSize = -1;

    /**
     * {@code onChange} fires after any user edit or command switch; {@code onSend} and {@code
     * onPrepareAgain} back the footer buttons.
     */
    CommandForm(
            Runnable onChange,
            Runnable onSend,
            Runnable onPrepareAgain,
            BooleanSupplier connected) {
        this.onChange = onChange;
        this.connected = connected;
        setWidthFull();
        setMinWidth("18rem");
        VerticalLayout head = new VerticalLayout(title, subtitle, note);
        head.setPadding(false);
        head.setSpacing(false);
        pills.setWidthFull();
        pills.setFlexWrap(FlexLayout.FlexWrap.WRAP);

        identifier.setPlaceholder("example.kz");
        identifier.setValueChangeMode(ValueChangeMode.EAGER);
        identifier.addValueChangeListener(event -> changed());
        for (TextField field :
                new TextField[] {
                    addStatus,
                    removeStatus,
                    currentExpiration,
                    years,
                    hostIpv4,
                    hostIpv6,
                    hostAddIpv4,
                    hostAddIpv6,
                    hostRemoveIpv4,
                    hostRemoveIpv6,
                    hostNewName,
                    transferAuthRoid
                }) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed());
        }
        addStatus.setPlaceholder("clientRenewProhibited");
        removeStatus.setPlaceholder("clientTransferProhibited");
        currentExpiration.setPlaceholder("2027-10-16");
        transferAction.setLabel("Действие трансфера");
        transferAction.setItems(TransferAction.values());
        transferAction.setItemLabelGenerator(TransferAction::wire);
        transferAction.setValue(TransferAction.QUERY);
        transferAction.addValueChangeListener(event -> changed());
        infoHosts.setLabel("Данные хостов в domain:info");
        infoHosts.setItems(DomainInfo.Hosts.values());
        infoHosts.setItemLabelGenerator(DomainInfo.Hosts::wireValue);
        infoHosts.setValue(DomainInfo.Hosts.ALL);
        infoHosts.addValueChangeListener(event -> changed());
        accountItems.setLabel("Данные аккаунта (пусто = стандартный набор)");
        accountItems.setItems(AccountInfo.Item.values());
        accountItems.setItemLabelGenerator(AccountInfo.Item::element);
        accountItems.addValueChangeListener(event -> changed());
        authInfo.setValueChangeMode(ValueChangeMode.EAGER);
        authInfo.addValueChangeListener(event -> changed());
        for (PasswordField field : new PasswordField[] {newPassword, confirmPassword}) {
            field.setMaxLength(16);
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed());
        }
        transliterationInput.setValueChangeMode(ValueChangeMode.EAGER);
        transliterationInput.addValueChangeListener(event -> changed());
        transliterationResult.setReadOnly(true);
        rdapType.setLabel("Тип RDAP-запроса");
        rdapType.setItems("domain", "nameserver", "entity", "domains", "help");
        rdapType.setValue("domain");
        rdapType.addValueChangeListener(event -> changed());
        rdapBaseUrl.setValueChangeMode(ValueChangeMode.EAGER);
        rdapBaseUrl.setPlaceholder("https://rdap.example.kz/");
        rdapBaseUrl.addValueChangeListener(event -> changed());
        signatureSigner.setLabel("Кто подписал документ");
        signatureSigner.setItems(DigitalSignature.SignerRole.values());
        signatureSigner.setValue(DigitalSignature.SignerRole.CURRENT_REGISTRANT);
        signatureSigner.addValueChangeListener(event -> changed());
        signatureUpload.setMaxFiles(1);
        signatureUpload.setMaxFileSize(DetachedSignature.MAX_FILE_BYTES);
        signatureUpload.setWidthFull();
        signatureUpload.addStartedListener(
                event -> {
                    signatureUploadVersion++;
                    signatureUploadName = event.getFileName();
                    signatureUploadSize = event.getContentLength();
                    signatureCms = "";
                    signatureInfo.setText("Проверяю CMS-файл…");
                    changed();
                });
        signatureUpload.addFileRejectedListener(
                event -> {
                    forgetSignatureUpload();
                    signatureInfo.setText("Файл отклонён: " + event.getErrorMessage());
                    changed();
                });
        signatureUpload.addFailedListener(
                event -> {
                    forgetSignatureUpload();
                    signatureInfo.setText("Загрузка CMS-файла не завершилась");
                    changed();
                });
        signatureUpload.addFileRemovedListener(
                event -> {
                    forgetSignatureUpload();
                    signatureInfo.setText(SIGNATURE_PROMPT);
                    changed();
                });

        VerticalLayout body =
                new VerticalLayout(
                        identifier,
                        addStatus,
                        removeStatus,
                        currentExpiration,
                        years,
                        transferAction,
                        infoHosts,
                        authInfo,
                        transferAuthRoid,
                        accountItems,
                        domainMutationForm,
                        contactMutationForm,
                        hostIpv4,
                        hostIpv6,
                        hostAddIpv4,
                        hostAddIpv6,
                        hostRemoveIpv4,
                        hostRemoveIpv6,
                        hostNewName,
                        newPassword,
                        confirmPassword,
                        transliterationInput,
                        transliterationResult,
                        rdapType,
                        rdapBaseUrl,
                        signatureSigner,
                        signatureUpload,
                        signatureInfo,
                        hint);
        body.setPadding(false);
        body.getChildren()
                .filter(HasSize.class::isInstance)
                .forEach(component -> ((HasSize) component).setWidthFull());

        note.getElement().setAttribute("aria-live", "polite");
        send.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        send.setEnabled(false);
        send.addClickListener(event -> onSend.run());
        prepareAgain.setTooltipText("Сформировать запрос заново с новым clTRID");
        prepareAgain.addClickListener(event -> onPrepareAgain.run());
        HorizontalLayout footer = new HorizontalLayout(prepareAgain, send);
        add(head, pills, body, footer);
    }

    private Upload createSignatureUpload() {
        return new Upload(
                UploadHandler.inMemory(
                        (metadata, bytes) -> {
                            long uploadVersion = signatureUploadVersion;
                            String normalized;
                            try {
                                normalized = DetachedSignature.readBase64(bytes);
                            } catch (IllegalArgumentException exception) {
                                getUI().ifPresent(
                                                ui ->
                                                        ui.access(
                                                                () -> {
                                                                    if (!currentSignatureUpload(
                                                                            uploadVersion,
                                                                            metadata.fileName(),
                                                                            metadata
                                                                                    .contentLength()))
                                                                        return;
                                                                    forgetSignatureUpload();
                                                                    signatureInfo.setText(
                                                                            "CMS отклонён: "
                                                                                    + exception
                                                                                            .getMessage());
                                                                    changed();
                                                                }));
                                return;
                            }
                            String sha256 =
                                    DetachedSignature.sha256Hex(
                                            Base64.getDecoder().decode(normalized));
                            getUI().ifPresent(
                                            ui ->
                                                    ui.access(
                                                            () -> {
                                                                if (!currentSignatureUpload(
                                                                                uploadVersion,
                                                                                metadata.fileName(),
                                                                                metadata
                                                                                        .contentLength())
                                                                        || !"tools:sign-send"
                                                                                .equals(command())
                                                                        || !connected
                                                                                .getAsBoolean())
                                                                    return;
                                                                signatureCms = normalized;
                                                                signatureInfo.setText(
                                                                        "CMS: "
                                                                                + metadata
                                                                                        .fileName()
                                                                                + " · SHA-256 "
                                                                                + sha256);
                                                                changed();
                                                            }));
                        }));
    }

    private boolean currentSignatureUpload(long version, String fileName, long fileSize) {
        return signatureUploadName != null
                && signatureUploadVersion == version
                && signatureUploadName.equals(fileName)
                && (signatureUploadSize < 0 || fileSize < 0 || signatureUploadSize == fileSize);
    }

    private void forgetSignatureUpload() {
        signatureUploadVersion++;
        signatureUploadName = null;
        signatureUploadSize = -1;
        signatureCms = "";
    }

    /** Field listeners stay quiet while the form itself rearranges fields. */
    private void changed() {
        if (!changing && onChange != null) onChange.run();
    }

    // ---------- command selection ----------

    String group() {
        return group;
    }

    String operation() {
        return operation;
    }

    String command() {
        return group + ':' + operation;
    }

    void setDefaults(Map<String, String> values) {
        defaults = Map.copyOf(values);
        domainMutationForm.setDefaults(defaults);
        contactMutationForm.setDefaults(defaults);
    }

    /** Commands whose request view is not an EPP command the XML view could resend as is. */
    boolean xmlCommand() {
        return switch (command()) {
            case "tools:translit",
                    "tools:rdap",
                    "tools:sign-doc",
                    "session:hello",
                    "session:passwd" ->
                    false;
            default -> true;
        };
    }

    /** Switches the group without notifying; the caller builds the first preview. */
    void selectGroup(String selected) {
        changing = true;
        group = selected;
        title.setText(
                switch (selected) {
                    case "contact" -> "Контакт";
                    case "host" -> "Хост";
                    case "poll" -> "Очередь poll";
                    case "account" -> "Аккаунт";
                    case "tools" -> "Инструменты";
                    case "session" -> "Сеанс";
                    default -> "Домен";
                });
        identifier.clear();
        if ("domain".equals(selected))
            identifier.setValue(defaults.getOrDefault("demo.domain.name", ""));
        else if ("contact".equals(selected))
            identifier.setValue(defaults.getOrDefault("demo.contact.id", ""));
        operation =
                switch (selected) {
                    case "poll" -> "req";
                    case "account" -> "info";
                    case "tools" -> "translit";
                    case "session" -> "hello";
                    default -> "check";
                };
        renderPills();
        identifier.setLabel(
                switch (selected) {
                    case "contact" -> "ID контакта";
                    case "host" -> "Имя хоста";
                    case "poll" -> "ID сообщения для ack";
                    default -> "Имя домена";
                });
        if ("check".equals(operation))
            identifier.setLabel(identifier.getLabel() + " (можно несколько через запятую)");
        identifier.setPlaceholder(
                switch (selected) {
                    case "contact" -> "CONTACT123";
                    case "host" -> "ns1.example.kz";
                    case "poll" -> "12345";
                    default -> "example.kz";
                });
        identifier.setVisible(needsIdentifier());
        configureFields();
        changing = false;
    }

    private void selectOperation(String selected) {
        if (selected.equals(operation)) return;
        operation = selected;
        markPills();
        configureFields();
        identifier.setLabel(
                switch (group) {
                            case "contact" -> "ID контакта";
                            case "host" -> "Имя хоста";
                            case "poll" -> "ID сообщения для ack";
                            default -> "Имя домена";
                        }
                        + ("check".equals(selected) ? " (можно несколько через запятую)" : ""));
        changed();
        focusIdentifierIfEmpty();
    }

    /** Rebuilds the command pills for a new group; within a group only the marker moves. */
    private void renderPills() {
        pills.removeAll();
        pillButtons.clear();
        for (String value : operationsFor(group)) {
            Button pill = new Button(value, event -> selectOperation(value));
            pillButtons.put(value, pill);
            pills.add(pill);
        }
        markPills();
    }

    private void markPills() {
        pillButtons.forEach(
                (value, pill) -> {
                    if (value.equals(operation)) pill.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
                    else pill.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
                    pill.getElement()
                            .setAttribute("aria-pressed", String.valueOf(value.equals(operation)));
                });
        subtitle.setText("Форма · " + command());
    }

    private static List<String> operationsFor(String group) {
        return switch (group) {
            case "poll" -> List.of("req", "ack");
            case "account" -> List.of("info");
            case "tools" -> List.of("translit", "sign-doc", "sign-send", "rdap");
            case "session" -> List.of("hello", "passwd");
            case "domain" ->
                    List.of(
                            "check",
                            "info",
                            "create",
                            "update",
                            "status",
                            "renew",
                            "transfer",
                            "restore",
                            "delete");
            case "contact" ->
                    List.of("check", "info", "create", "update", "status", "transfer", "delete");
            case "host" -> List.of("check", "info", "create", "update", "delete");
            default -> List.of("check", "info");
        };
    }

    private void configureFields() {
        boolean wasChanging = changing;
        changing = true;
        String command = command();
        domainMutationForm.configure(command);
        contactMutationForm.configure(command);
        clearInputs();
        boolean statusCommand =
                "domain:status".equals(command)
                        || "contact:status".equals(command)
                        || "host:update".equals(command);
        boolean transferCommand =
                "domain:transfer".equals(command) || "contact:transfer".equals(command);
        addStatus.setVisible(statusCommand);
        removeStatus.setVisible(statusCommand);
        addStatus.setPlaceholder(
                "domain:status".equals(command)
                        ? "clientRenewProhibited"
                        : "clientDeleteProhibited");
        removeStatus.setPlaceholder("clientUpdateProhibited");
        currentExpiration.setVisible("domain:renew".equals(command));
        years.setVisible("domain:renew".equals(command) || "domain:transfer".equals(command));
        // Every transfer form starts from the read-only query, never a leftover request.
        transferAction.setValue(TransferAction.QUERY);
        transferAction.setVisible(transferCommand);
        infoHosts.setVisible("domain:info".equals(command));
        authInfo.setVisible(
                transferCommand || "domain:info".equals(command) || "contact:info".equals(command));
        authInfo.setLabel(
                command.startsWith("contact:")
                        ? "authInfo контакта (необязательно для info)"
                        : "authInfo домена (необязательно для info)");
        transferAuthRoid.setVisible("domain:transfer".equals(command));
        accountItems.setVisible("account:info".equals(command));
        accountItems.clear();
        hostIpv4.setVisible("host:create".equals(command));
        hostIpv6.setVisible("host:create".equals(command));
        hostAddIpv4.setVisible("host:update".equals(command));
        hostAddIpv6.setVisible("host:update".equals(command));
        hostRemoveIpv4.setVisible("host:update".equals(command));
        hostRemoveIpv6.setVisible("host:update".equals(command));
        hostNewName.setVisible("host:update".equals(command));
        newPassword.setVisible("session:passwd".equals(command));
        confirmPassword.setVisible("session:passwd".equals(command));
        transliterationInput.setVisible("tools:translit".equals(command));
        transliterationResult.setVisible("tools:translit".equals(command));
        rdapType.setVisible("tools:rdap".equals(command));
        rdapBaseUrl.setVisible("tools:rdap".equals(command));
        signatureSigner.setVisible("tools:sign-send".equals(command));
        signatureUpload.setVisible("tools:sign-send".equals(command));
        signatureInfo.setVisible("tools:sign-send".equals(command));
        send.setText(
                switch (command) {
                    case "account:info" -> "Получить данные";
                    case "tools:sign-doc" -> "Создать документ";
                    case "tools:rdap" -> "Выполнить RDAP";
                    case "session:passwd" -> "Сменить пароль";
                    default -> "OK";
                });
        send.getElement()
                .setAttribute(
                        "aria-label",
                        "OK".equals(send.getText()) ? "Отправить форму" : send.getText());
        send.setVisible(!"tools:translit".equals(command));
        prepareAgain.setVisible(xmlCommand());
        if ("domain:renew".equals(command)) years.setValue("1");
        if ("domain:transfer".equals(command)) years.setValue("0");
        hint.setText(hintFor(command));
        hint.setVisible(!hint.getText().isBlank());
        changing = wasChanging;
    }

    private static String hintFor(String command) {
        return switch (command) {
            case "domain:status" ->
                    "Только client-статусы. clientUpdateProhibited снимайте отдельной командой; clientHold отключает домен от DNS.";
            case "contact:status" ->
                    "Только client-статусы. clientUpdateProhibited снимайте отдельной командой.";
            case "domain:renew" ->
                    "exDate возьмите из domain info. Сервер проверяет эту дату перед продлением.";
            case "domain:transfer" ->
                    "Для request нужен authInfo. Период 0 означает без добавления лет.";
            case "contact:transfer" -> "Для request нужен authInfo контакта.";
            case "domain:delete" -> "Удаление домена требует отдельного подтверждения.";
            case "contact:delete", "host:delete" ->
                    "Удаление объекта требует отдельного подтверждения.";
            case "host:create" ->
                    "Для дочернего хоста внутри домена обычно нужны IP-адреса. Для внешнего хоста они могут не требоваться.";
            case "host:update" ->
                    "Укажите только изменения. clientUpdateProhibited снимайте отдельной командой.";
            case "poll:ack" ->
                    "ACK удаляет сообщение из очереди. Сначала прочитайте его через req.";
            case "tools:translit" ->
                    "Локальный расчёт по таблицам KazNIC. Текст не отправляется на EPP-сервер.";
            case "tools:sign-send" ->
                    "Отправляет detached CMS/CAdES-T подпись подтверждения личности через kz-law-ext. Перед отправкой проверьте домен, роль подписанта и XML.";
            case "tools:sign-doc" ->
                    "Читает domain:info и registrant contact:info, затем создаёт точный UTF-8 документ для detached подписи. Реестр не изменяется.";
            case "tools:rdap" ->
                    "Публичный HTTPS RDAP. Для entity, domains и help укажите base URL; domain и nameserver могут использовать IANA bootstrap.";
            case "session:hello" ->
                    "Проверяет доступность сервера и показывает его текущее приветствие.";
            case "session:passwd" ->
                    "Пароль меняется только при входе (login с newPW): текущий сеанс завершится, клиент войдёт заново. После кода 1000 новый пароль записывается в файл аккаунта. В XML пароли скрыты, clTRID при отправке будет новым.";
            default -> "";
        };
    }

    // ---------- inputs ----------

    private boolean needsIdentifier() {
        return !"account".equals(group)
                && !"session".equals(group)
                && !"tools:translit".equals(command())
                && !("tools:rdap".equals(command()) && "help".equals(rdapType.getValue()))
                && (!"poll".equals(group) || "ack".equals(operation));
    }

    void refreshIdentifierVisibility() {
        identifier.setVisible(needsIdentifier());
    }

    String identifier() {
        return identifier.getValue();
    }

    /**
     * Fills the identifier field; the eager listener refreshes the request preview automatically.
     */
    void setIdentifier(String value) {
        identifier.setValue(value == null ? "" : value);
    }

    /** Which required input is empty, or an empty string when the command can be built. */
    String missingInput() {
        String command = command();
        if (identifier.isVisible() && identifier.isEmpty())
            return "Укажите поле «" + identifier.getLabel() + "»";
        if ("session:passwd".equals(command)) {
            if (newPassword.isEmpty()) return "Введите новый пароль";
            if (!newPassword.getValue().equals(confirmPassword.getValue()))
                return confirmPassword.isEmpty() ? "Повторите новый пароль" : "Пароли не совпадают";
        }
        if ("tools:rdap".equals(command)
                && rdapBaseUrl.isEmpty()
                && ("entity".equals(rdapType.getValue())
                        || "domains".equals(rdapType.getValue())
                        || "help".equals(rdapType.getValue())))
            return "Для этого типа запроса укажите RDAP base URL";
        if (domainMutationForm.isVisible() && !domainMutationForm.ready())
            return "Заполните обязательные поля формы";
        if (contactMutationForm.isVisible() && !contactMutationForm.ready())
            return "contact:create".equals(command)
                    ? "Нужны имя или организация, улица, город, email и authInfo"
                    : "Укажите хотя бы одно изменение контакта";
        if ("tools:sign-send".equals(command) && signatureCms.isBlank())
            return "Загрузите CMS-файл подписи";
        if ("status".equals(operation) && addStatus.isEmpty() && removeStatus.isEmpty())
            return "Укажите статусы, которые нужно добавить или снять";
        if ("domain:renew".equals(command) && currentExpiration.isEmpty())
            return "Укажите текущий exDate из domain info";
        if ("transfer".equals(operation)
                && transferAction.getValue() == TransferAction.REQUEST
                && authInfo.isEmpty()) return "Для request укажите authInfo";
        if ("host:update".equals(command)
                && addStatus.isEmpty()
                && removeStatus.isEmpty()
                && hostAddIpv4.isEmpty()
                && hostAddIpv6.isEmpty()
                && hostRemoveIpv4.isEmpty()
                && hostRemoveIpv6.isEmpty()
                && hostNewName.isEmpty()) return "Укажите хотя бы одно изменение хоста";
        return "";
    }

    /** Field values in the keys EppConnectionService.prepare expects. */
    Map<String, String> fields() {
        Map<String, String> fields = new HashMap<>();
        fields.put("addStatus", addStatus.getValue());
        fields.put("removeStatus", removeStatus.getValue());
        fields.put("currentExpiration", currentExpiration.getValue());
        fields.put("years", years.getValue());
        fields.put("transferAction", transferAction.getValue().name());
        fields.put("infoHosts", infoHosts.getValue().name());
        fields.put("authInfo", authInfo.getValue());
        fields.put("transferAuthRoid", transferAuthRoid.getValue());
        fields.put(
                "accountItems",
                accountItems.getValue().stream()
                        .map(Enum::name)
                        .sorted()
                        .collect(Collectors.joining(",")));
        fields.put("hostIpv4", hostIpv4.getValue());
        fields.put("hostIpv6", hostIpv6.getValue());
        fields.put("hostAddIpv4", hostAddIpv4.getValue());
        fields.put("hostAddIpv6", hostAddIpv6.getValue());
        fields.put("hostRemoveIpv4", hostRemoveIpv4.getValue());
        fields.put("hostRemoveIpv6", hostRemoveIpv6.getValue());
        fields.put("hostNewName", hostNewName.getValue());
        fields.putAll(domainMutationForm.values());
        fields.putAll(contactMutationForm.values());
        fields.put("signatureCms", signatureCms);
        fields.put("signatureSignerRole", signatureSigner.getValue().name());
        return fields;
    }

    TransferAction transferAction() {
        return transferAction.getValue();
    }

    String newPassword() {
        return newPassword.getValue();
    }

    void clearPasswords() {
        newPassword.clear();
        confirmPassword.clear();
    }

    String rdapType() {
        return rdapType.getValue();
    }

    String rdapBaseUrl() {
        return rdapBaseUrl.getValue();
    }

    /** The RDAP request line shown in the XML view before the lookup. */
    String rdapPreview() {
        return "GET "
                + rdapType.getValue()
                + (identifier.isVisible() ? "/" + identifier.getValue() : "")
                + (rdapBaseUrl.isEmpty()
                        ? " · адрес через IANA bootstrap"
                        : " · " + rdapBaseUrl.getValue());
    }

    /** Local Russian and Kazakh transliteration; nothing is sent to the server. */
    void showTransliteration() {
        String source = transliterationInput.getValue();
        transliterationResult.setValue(
                source.isBlank()
                        ? ""
                        : "RU: "
                                + Transliterator.transliterate(source, Transliterator.Language.RU)
                                + "\nKK: "
                                + Transliterator.transliterate(source, Transliterator.Language.KK));
    }

    // ---------- footer ----------

    void note(String text) {
        note.setText(text);
        note.getElement().removeAttribute("role");
    }

    void error(String text) {
        note.setText(text);
        note.getElement().setAttribute("role", "alert");
    }

    void setSendEnabled(boolean enabled) {
        send.setEnabled(enabled);
    }

    boolean sendEnabled() {
        return send.isEnabled();
    }

    void focusIdentifier() {
        if (identifier.isVisible()) identifier.focus();
    }

    private void focusIdentifierIfEmpty() {
        if (identifier.isVisible() && identifier.isEmpty()) identifier.focus();
    }

    /** Forgets every value, e.g. on logout; the selected group and command stay. */
    void clear() {
        boolean wasChanging = changing;
        changing = true;
        identifier.clear();
        domainMutationForm.clearValues();
        contactMutationForm.clearValues();
        clearInputs();
        note("");
        send.setEnabled(false);
        changing = wasChanging;
    }

    private void clearInputs() {
        addStatus.clear();
        removeStatus.clear();
        currentExpiration.clear();
        years.clear();
        authInfo.clear();
        transferAuthRoid.clear();
        accountItems.clear();
        transliterationInput.clear();
        transliterationResult.clear();
        rdapType.setValue("domain");
        rdapBaseUrl.clear();
        forgetSignatureUpload();
        if (signatureUpload.isUploading()) signatureUpload.interruptUpload();
        signatureUpload.clearFileList();
        signatureInfo.setText(SIGNATURE_PROMPT);
        for (TextField field :
                new TextField[] {
                    hostIpv4,
                    hostIpv6,
                    hostAddIpv4,
                    hostAddIpv6,
                    hostRemoveIpv4,
                    hostRemoveIpv6,
                    hostNewName
                }) field.clear();
        clearPasswords();
    }
}
