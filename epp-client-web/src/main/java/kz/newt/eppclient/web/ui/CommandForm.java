package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H5;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.tabs.TabsVariant;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.AccountInfo;
import kz.newt.eppclient.kaznic.v2026.Transliterator;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.SessionHandles;

/**
 * Command form with operation tabs, command-specific fields and a persistent submission footer.
 * Required inputs are resolved locally; server communication is delegated to the workbench.
 */
final class CommandForm extends VerticalLayout {
    private final Runnable onChange;

    private final Tabs operations = new Tabs();
    private final Map<String, Tab> operationTabs = new LinkedHashMap<>();
    private final FormHint hint = new FormHint();
    private final FormLayout fieldsGrid = Ui.form();
    private final H5 objectSection = Ui.section("Объект запроса");
    private final H5 parametersSection = Ui.section("Параметры запроса");
    private final LiveComboBox identifier = new LiveComboBox("Имя домена");
    private SessionHandles handles;
    private final MultiSelectComboBox<String> addStatus =
            new MultiSelectComboBox<>("Добавить статусы");
    private final MultiSelectComboBox<String> removeStatus =
            new MultiSelectComboBox<>("Снять статусы");
    private final Button loadStatuses =
            new Button("Загрузить текущие статусы", VaadinIcon.DOWNLOAD_ALT.create());
    private Runnable onLoadStatuses = () -> {};

    /** Identifier whose info reply narrowed the status lists; null while the lists are full. */
    private String statusesFor;

    private final TextField currentExpiration = new TextField("Дата окончания (exDate)");
    private final IntegerSlider years = new IntegerSlider("Период", 0, 10);
    private final Select<TransferAction> transferAction = new Select<>();
    private final Select<DomainInfo.Hosts> infoHosts = new Select<>();
    private final PasswordField authInfo = new PasswordField("Код доступа (authInfo)");
    private final TextField transferAuthRoid = new TextField("ROID владельца authInfo");
    private final CheckboxGroup<AccountInfo.Item> accountItems = new CheckboxGroup<>();
    private final DomainMutationForm domainMutationForm = new DomainMutationForm(this::changed);
    private final ContactMutationForm contactMutationForm = new ContactMutationForm(this::changed);
    private final HostForm hostForm = new HostForm(this::changed);
    private final PasswordField newPassword = new PasswordField("Новый пароль");
    private final PasswordField confirmPassword = new PasswordField("Подтверждение нового пароля");
    private final TextArea transliterationInput = new TextArea("Текст для транслитерации");
    private final TextArea transliterationResult = new TextArea("Результат");
    private final Select<String> rdapType = new Select<>();
    private final TextField rdapBaseUrl = new TextField("Адрес RDAP-сервера");
    private final SignatureForm signature;
    private final Span note = Ui.secondary(new Span());
    private final Button send = new Button("Отправить запрос");
    private final Button prepareAgain = new Button("Новый запрос", VaadinIcon.REFRESH.create());

    private String group = "domain";
    private String operation = "check";
    private boolean changing;
    private Map<String, String> defaults = Map.of();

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
        signature =
                new SignatureForm(
                        this::changed,
                        () -> "tools:sign-send".equals(command()) && connected.getAsBoolean());
        setSizeFull();
        setMinHeight("0");
        setMinWidth("18rem");
        setPadding(false);
        setSpacing(false);
        addClassName("command-form");

        operations.setWidthFull();
        // Compact tabs, so all nine domain operations fit a half-width panel.
        operations.addThemeVariants(TabsVariant.SMALL);
        operations.addSelectedChangeListener(
                event -> {
                    // Rebuilding the tabs selects one too; only a click switches the command.
                    if (event.isFromClient() && event.getSelectedTab() != null)
                        selectOperation(event.getSelectedTab().getLabel());
                });

        FormExamples.hint(identifier, FormExamples.DOMAIN);
        identifier.setClearButtonVisible(true);
        // Vaadin refuses setValue before any items are set; the lists fill in suggest(...).
        identifier.setItems(List.of());
        identifier.addValueChangeListener(event -> changed());
        identifier.onInput(this::changed);
        identifier.setAllowCustomValue(true);
        identifier.addCustomValueSetListener(event -> setIdentifier(event.getDetail()));
        for (TextField field : new TextField[] {currentExpiration, transferAuthRoid}) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed());
        }
        for (MultiSelectComboBox<String> field : List.of(addStatus, removeStatus)) {
            field.setAllowCustomValue(true);
            field.addCustomValueSetListener(event -> addCustomStatus(field, event.getDetail()));
            field.addValueChangeListener(event -> changed());
            field.setPlaceholder("Выберите статусы");
            field.setHelperText("Можно выбрать несколько");
            // Full column width: the drop-down list takes the field's width.
            field.setWidthFull();
        }
        loadStatuses.setTooltipText(
                "Получить info объекта и оставить в списках только применимые статусы");
        loadStatuses.addClickListener(event -> onLoadStatuses.run());
        currentExpiration.setPlaceholder("YYYY-MM-DD");
        currentExpiration.setHelperText("Текущая дата окончания из domain:info");
        authInfo.setPlaceholder("Действующий authInfo этого объекта");
        transferAuthRoid.setPlaceholder("ROID из данных реестра");
        newPassword.setHelperText("От 6 до 16 символов");
        FormExamples.hint(transliterationInput, FormExamples.TRANSLITERATION);
        years.setMinMaxVisible(true);
        years.addValueChangeListener(
                event -> {
                    labelYears();
                    changed();
                });
        transferAction.setLabel("Операция переноса");
        transferAction.setItems(TransferAction.values());
        transferAction.setItemLabelGenerator(TransferAction::wire);
        transferAction.setRenderer(Ui.twoLines(TransferAction::wire, CommandCatalog::describe));
        transferAction.setValue(TransferAction.QUERY);
        transferAction.addValueChangeListener(event -> changed());
        infoHosts.setLabel("Данные хостов в domain:info");
        infoHosts.setItems(DomainInfo.Hosts.values());
        infoHosts.setItemLabelGenerator(DomainInfo.Hosts::wireValue);
        infoHosts.setRenderer(Ui.twoLines(DomainInfo.Hosts::wireValue, CommandCatalog::describe));
        infoHosts.setValue(DomainInfo.Hosts.ALL);
        infoHosts.addValueChangeListener(event -> changed());
        accountItems.setLabel("Данные учётной записи");
        accountItems.setHelperText("По умолчанию используется стандартный набор");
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
        transliterationInput.setMinHeight("6rem");
        transliterationInput.addValueChangeListener(event -> changed());
        transliterationResult.setReadOnly(true);
        rdapType.setLabel("Тип RDAP-запроса");
        rdapType.setItems("domain", "nameserver", "entity", "domains", "help");
        rdapType.setRenderer(Ui.twoLines(type -> type, CommandCatalog::describeRdap));
        rdapType.setItemLabelGenerator(type -> type);
        rdapType.setValue("domain");
        rdapType.addValueChangeListener(
                event -> {
                    updateIdentifierExample();
                    changed();
                });
        rdapBaseUrl.setValueChangeMode(ValueChangeMode.EAGER);
        rdapBaseUrl.setPlaceholder("https://…");
        rdapBaseUrl.setHelperText("HTTPS; пусто — rdap.nic.kz для .kz и .қаз, иначе через IANA");
        rdapBaseUrl.addValueChangeListener(event -> changed());

        // Pairs share a row when the panel is wide enough; long inputs take the whole row.
        fieldsGrid.add(objectSection, 2);
        fieldsGrid.add(identifier, 2);
        fieldsGrid.add(parametersSection, 2);
        fieldsGrid.add(
                loadStatuses,
                addStatus,
                removeStatus,
                currentExpiration,
                years,
                transferAction,
                infoHosts,
                authInfo,
                transferAuthRoid);
        // Each status list gets a full row, so long codes and selected chips stay readable.
        fieldsGrid.setColspan(loadStatuses, 2);
        fieldsGrid.setColspan(addStatus, 2);
        fieldsGrid.setColspan(removeStatus, 2);
        fieldsGrid.add(accountItems, 2);
        fieldsGrid.add(newPassword, confirmPassword);
        fieldsGrid.add(transliterationInput, 2);
        fieldsGrid.add(transliterationResult, 2);
        fieldsGrid.add(rdapType, rdapBaseUrl);
        Span legend = new Span(FormExamples.LEGEND);
        legend.addClassName("epp-form-legend");
        VerticalLayout body =
                new VerticalLayout(
                        legend,
                        hint,
                        fieldsGrid,
                        domainMutationForm,
                        contactMutationForm,
                        hostForm,
                        signature);
        body.setWidthFull();
        body.setPadding(false);
        body.setSpacing(false);
        body.addClassName("command-form-body");
        Scroller scroller = Ui.scroller(body);
        scroller.setWidthFull();
        scroller.setMinHeight("0");

        VerticalLayout head = new VerticalLayout(operations);
        head.setWidthFull();
        head.setPadding(false);
        head.addClassName("command-form-header");

        note.getElement().setAttribute("aria-live", "polite");
        note.addClassName("command-form-note");
        send.addThemeVariants(ButtonVariant.PRIMARY);
        send.addClassName("command-form-submit");
        send.setEnabled(false);
        send.addClickListener(event -> onSend.run());
        // Scoped to the form: in the XML editor Ctrl+Enter already inserts a line.
        send.addClickShortcut(Key.ENTER, KeyModifier.CONTROL).listenOn(this);
        send.setTooltipText("Ctrl+Enter");
        prepareAgain.setTooltipText("Сформировать запрос заново с новым clTRID");
        prepareAgain.addClickListener(event -> onPrepareAgain.run());
        HorizontalLayout footer = new HorizontalLayout(note, prepareAgain, send);
        footer.setWidthFull();
        footer.setPadding(false);
        footer.setSpacing(false);
        footer.addClassName("command-form-footer");
        footer.setAlignItems(Alignment.CENTER);
        footer.expand(note);
        add(head, scroller, footer);
        expand(scroller);
    }

    /** Registers the action that retrieves the domain's current name servers. */
    void onLoadNameservers(Runnable action) {
        domainMutationForm.onLoadNameservers(action);
    }

    /** Registers the action that signs the identity document in NCALayer. */
    void onNcaLayerSign(Runnable action) {
        signature.onNcaLayer(action);
    }

    /** Signature part of the sign-send form. */
    SignatureForm signature() {
        return signature;
    }

    /** Registers the action that retrieves the object's current statuses through info. */
    void onLoadStatuses(Runnable action) {
        onLoadStatuses = action;
    }

    private void changed() {
        // Statuses loaded for one object do not describe another one.
        if (statusesFor != null && !statusesFor.equalsIgnoreCase(identifier())) resetStatusLists();
        if (!changing && onChange != null) {
            updateRequirements();
            onChange.run();
        }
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

    /** Whether the XML view may resend the request of the current command as is. */
    boolean xmlCommand() {
        return CommandCatalog.xmlCommand(command());
    }

    /** Switches the group without notifying; the caller builds the first preview. */
    void selectGroup(String selected) {
        changing = true;
        group = selected;
        identifier.clear();
        if ("domain".equals(selected)) setIdentifier(defaults.getOrDefault("form.domain.name", ""));
        else if ("contact".equals(selected))
            setIdentifier(defaults.getOrDefault("form.contact.id", ""));
        operation = CommandCatalog.firstOperation(selected);
        renderOperations();
        identifier.setLabel(CommandCatalog.identifierLabel(group, operation));
        FormExamples.hint(identifier, CommandCatalog.identifierPlaceholder(selected));
        identifier.setVisible(needsIdentifier());
        configureFields();
        if (handles != null) suggest(handles);
        changing = false;
    }

    private void selectOperation(String selected) {
        if (selected.equals(operation)) return;
        operation = selected;
        markOperation();
        configureFields();
        identifier.setLabel(CommandCatalog.identifierLabel(group, selected));
        changed();
        focusIdentifierIfEmpty();
    }

    /** Switches to an operation of the current group, as a click on its tab does. */
    void openOperation(String selected) {
        if (CommandCatalog.operationsFor(group).contains(selected)) selectOperation(selected);
    }

    /** Rebuilds the operation tabs for a new group; within a group only the selection moves. */
    private void renderOperations() {
        operations.removeAll();
        operationTabs.clear();
        for (String value : CommandCatalog.operationsFor(group)) {
            Tab tab = new Tab(value);
            tab.setTooltipText(CommandCatalog.operationDescription(value));
            operationTabs.put(value, tab);
            operations.add(tab);
        }
        markOperation();
    }

    private void markOperation() {
        Tab selected = operationTabs.get(operation);
        if (selected != null && operations.getSelectedTab() != selected)
            operations.setSelectedTab(selected);
    }

    private void configureFields() {
        boolean wasChanging = changing;
        changing = true;
        String command = command();
        domainMutationForm.configure(command);
        contactMutationForm.configure(command);
        hostForm.configure(command);
        clearInputs();
        boolean statusCommand =
                "domain:status".equals(command)
                        || "contact:status".equals(command)
                        || "host:update".equals(command);
        boolean transferCommand =
                "domain:transfer".equals(command) || "contact:transfer".equals(command);
        addStatus.setVisible(statusCommand);
        removeStatus.setVisible(statusCommand);
        loadStatuses.setVisible(statusCommand);
        resetStatusLists();
        currentExpiration.setVisible("domain:renew".equals(command));
        configureYears(command);
        // Every transfer form starts from the read-only query, never a leftover request.
        transferAction.setValue(TransferAction.QUERY);
        transferAction.setVisible(transferCommand);
        infoHosts.setVisible("domain:info".equals(command));
        authInfo.setVisible(
                transferCommand || "domain:info".equals(command) || "contact:info".equals(command));
        authInfo.setLabel("Код доступа (authInfo)");
        transferAuthRoid.setVisible("domain:transfer".equals(command));
        accountItems.setVisible("account:info".equals(command));
        accountItems.clear();
        newPassword.setVisible("session:passwd".equals(command));
        confirmPassword.setVisible("session:passwd".equals(command));
        transliterationInput.setVisible("tools:translit".equals(command));
        transliterationResult.setVisible("tools:translit".equals(command));
        rdapType.setVisible("tools:rdap".equals(command));
        rdapBaseUrl.setVisible("tools:rdap".equals(command));
        signature.setVisible("tools:sign-send".equals(command));
        send.setText(CommandCatalog.sendText(command));
        send.getElement().setAttribute("aria-label", send.getText());
        send.setVisible(!"tools:translit".equals(command));
        prepareAgain.setVisible(xmlCommand());
        hint.setText(CommandCatalog.hintFor(command));
        refreshIdentifierVisibility();
        updateIdentifierExample();
        identifier.setHelperText(
                "check".equals(operation) ? "Несколько значений — через запятую" : "");
        updateRequirements();
        changing = wasChanging;
    }

    /** Renew adds at least one year; a transfer may keep the period (0). */
    private void configureYears(String command) {
        boolean renew = "domain:renew".equals(command);
        years.setVisible(renew || "domain:transfer".equals(command));
        years.setMin(renew ? 1 : 0);
        years.setValue(renew ? 1 : 0);
        labelYears();
    }

    /** The label carries the slider's value, so no bubble has to cover the label. */
    private void labelYears() {
        int value = years.getValue();
        years.setLabel(
                "domain:renew".equals(command())
                        ? "Продлить на: " + CommandCatalog.years(value)
                        : "Добавить при переносе: "
                                + (value == 0 ? "не продлевать" : CommandCatalog.years(value)));
    }

    // ---------- inputs ----------

    private boolean needsIdentifier() {
        return !"account".equals(group)
                && !"session".equals(group)
                && !"tools:translit".equals(command())
                && !("tools:rdap".equals(command()) && "help".equals(rdapType.getValue()))
                && (!"poll".equals(group) || "ack".equals(operation));
    }

    private void updateIdentifierExample() {
        String example = CommandCatalog.identifierPlaceholder(group);
        if ("tools:rdap".equals(command())) {
            example =
                    switch (rdapType.getValue()) {
                        case "nameserver" -> FormExamples.HOST;
                        case "entity" -> FormExamples.CONTACT_ID;
                        default -> FormExamples.DOMAIN;
                    };
        }
        FormExamples.update(identifier, example);
    }

    void refreshIdentifierVisibility() {
        identifier.setVisible(needsIdentifier());
        objectSection.setVisible(identifier.isVisible());
        boolean parameters =
                fieldsGrid
                        .getChildren()
                        .anyMatch(
                                field ->
                                        field != identifier
                                                && field != objectSection
                                                && field != parametersSection
                                                && field.isVisible());
        parametersSection.setVisible(parameters);
        fieldsGrid.setVisible(identifier.isVisible() || parameters);
    }

    String identifier() {
        // An empty ComboBox yields null, not "", and Map.copyOf(fields) rejects null values.
        return FormExamples.value(identifier);
    }

    /** Fills the identifier field; its listener refreshes the request preview automatically. */
    void setIdentifier(String value) {
        identifier.setValue(value == null || value.isEmpty() ? null : value);
    }

    /**
     * Populates identifier suggestions for the current command group from the active session.
     * Refreshing suggestions preserves the entered value.
     */
    void suggest(SessionHandles handles) {
        this.handles = handles;
        boolean wasChanging = changing;
        changing = true;
        try {
            List<String> suggestions =
                    switch (group) {
                        case "contact" -> handles.contacts();
                        case "host" -> handles.hosts();
                        default -> handles.domains();
                    };
            identifier.suggestions(suggestions);
            identifier.setAllowCustomValue(true);
            identifier.getElement().setAttribute("title", sessionHint(suggestions));
            domainMutationForm.suggest(handles.contacts());
        } finally {
            changing = wasChanging;
        }
    }

    private static String sessionHint(List<String> suggestions) {
        return suggestions.isEmpty()
                ? "Список объектов текущего сеанса пуст"
                : "Объекты текущего сеанса: " + suggestions.size();
    }

    /** Which required input is empty, or an empty string when the command can be built. */
    String missingInput() {
        String command = command();
        if (identifier.isVisible() && FormExamples.empty(identifier))
            return "Не заполнено поле «" + identifier.getLabel() + "»";
        if ("session:passwd".equals(command)) {
            if (newPassword.isEmpty()) return "Требуется новый пароль";
            if (!newPassword.getValue().equals(confirmPassword.getValue()))
                return confirmPassword.isEmpty()
                        ? "Требуется подтверждение нового пароля"
                        : "Пароли не совпадают";
        }
        if ("tools:rdap".equals(command)
                && rdapBaseUrl.isEmpty()
                && ("entity".equals(rdapType.getValue())
                        || "domains".equals(rdapType.getValue())
                        || "help".equals(rdapType.getValue())))
            return "Выбранный тип запроса требует адреса RDAP-сервера";
        if (domainMutationForm.isVisible() && !domainMutationForm.ready())
            return "Не заполнены обязательные поля формы";
        if (contactMutationForm.isVisible() && !contactMutationForm.ready())
            return "contact:create".equals(command)
                    ? "Требуются имя или организация, улица, город, email и authInfo"
                    : "Изменения контакта не заданы";
        if ("tools:sign-send".equals(command) && !signature.ready())
            return "Требуется CMS-файл подписи";
        if ("status".equals(operation) && addStatus.isEmpty() && removeStatus.isEmpty())
            return "Не заданы статусы для добавления или снятия";
        if ("domain:renew".equals(command) && currentExpiration.isEmpty())
            return "Требуется текущая дата exDate из domain:info";
        if ("transfer".equals(operation)
                && transferAction.getValue() == TransferAction.REQUEST
                && authInfo.isEmpty()) return "Операция request требует authInfo";
        if ("host:update".equals(command)
                && addStatus.isEmpty()
                && removeStatus.isEmpty()
                && !hostForm.hasChanges()) return "Изменения хоста не заданы";
        if (addStatus.isVisible()) {
            Set<String> both = new LinkedHashSet<>(addStatus.getSelectedItems());
            both.retainAll(removeStatus.getSelectedItems());
            if (!both.isEmpty())
                return "Статус "
                        + String.join(", ", both)
                        + " указан одновременно в «Добавить статусы» и «Снять статусы»";
            Set<String> remove = removeStatus.getSelectedItems();
            if (remove.contains("clientUpdateProhibited")
                    && (!addStatus.isEmpty()
                            || remove.size() > 1
                            || ("host:update".equals(command) && hostForm.hasChanges())))
                return "Снятие clientUpdateProhibited выполняется отдельной командой, без других"
                        + " изменений";
        }
        return "";
    }

    /** Required marks follow the command and conditional inputs, including transfer request. */
    private void updateRequirements() {
        Ui.requirement(identifier, needsIdentifier());
        boolean statuses = "status".equals(operation);
        Ui.requirement(addStatus, statuses && removeStatus.isEmpty());
        Ui.requirement(removeStatus, statuses && addStatus.isEmpty());
        Ui.requirement(currentExpiration, "domain:renew".equals(command()));
        Ui.requirement(years, "domain:renew".equals(command()));
        Ui.requirement(transferAction, true);
        Ui.requirement(infoHosts, false);
        Ui.requirement(
                authInfo,
                "transfer".equals(operation)
                        && transferAction.getValue() == TransferAction.REQUEST);
        Ui.requirement(transferAuthRoid, false);
        Ui.requirement(accountItems, false);
        Ui.requirement(newPassword, true);
        Ui.requirement(confirmPassword, true);
        Ui.requirement(transliterationInput, false);
        Ui.requirement(rdapType, true);
        Ui.requirement(
                rdapBaseUrl,
                !"domain".equals(rdapType.getValue()) && !"nameserver".equals(rdapType.getValue()));
    }

    /** Field values in the keys EppConnectionService.prepare expects. */
    Map<String, String> fields() {
        Map<String, String> fields = new HashMap<>();
        fields.put("addStatus", String.join(", ", addStatus.getSelectedItems()));
        fields.put("removeStatus", String.join(", ", removeStatus.getSelectedItems()));
        fields.put("currentExpiration", currentExpiration.getValue());
        fields.put("years", String.valueOf(years.getValue()));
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
        fields.putAll(hostForm.values());
        fields.putAll(domainMutationForm.values());
        fields.putAll(contactMutationForm.values());
        fields.putAll(signature.values());
        return fields;
    }

    TransferAction transferAction() {
        return transferAction.getValue();
    }

    /** Fills the renew field «Дата окончания (exDate)» with a YYYY-MM-DD date. */
    void setCurrentExpiration(String date) {
        currentExpiration.setValue(date == null ? "" : date);
    }

    /**
     * Narrows the status lists to the statuses of {@code id} from its info reply: «Снять» offers
     * the client statuses that are set, «Добавить» those that are not. Typed codes stay possible.
     */
    void setCurrentStatuses(String id, List<String> current) {
        if (!addStatus.isVisible() || !id.equalsIgnoreCase(identifier())) return;
        List<String> all = clientStatuses(command());
        List<String> set = all.stream().filter(current::contains).toList();
        List<String> unset = all.stream().filter(code -> !current.contains(code)).toList();
        List<String> other = current.stream().filter(code -> !all.contains(code)).toList();
        statusesFor = null;
        boolean wasChanging = changing;
        changing = true;
        try {
            statusItems(removeStatus, set);
            statusItems(addStatus, unset);
            removeStatus.setHelperText(
                    (set.isEmpty()
                                    ? "Клиентские статусы не установлены"
                                    : "Установлены: " + String.join(", ", set))
                            + (other.isEmpty() ? "" : " · прочие: " + String.join(", ", other)));
            addStatus.setHelperText(
                    unset.isEmpty()
                            ? "Все клиентские статусы уже установлены"
                            : "Не установлены: " + String.join(", ", unset));
            statusesFor = id;
        } finally {
            changing = wasChanging;
        }
        updateRequirements();
    }

    /** Restores the full client-status lists of the command, e.g. for another object. */
    private void resetStatusLists() {
        statusesFor = null;
        boolean wasChanging = changing;
        changing = true;
        try {
            List<String> statuses = clientStatuses(command());
            statusItems(addStatus, statuses);
            statusItems(removeStatus, statuses);
            addStatus.setHelperText("Можно выбрать несколько");
            removeStatus.setHelperText("Можно выбрать несколько");
        } finally {
            changing = wasChanging;
        }
    }

    /** Replaces the offered codes, keeping selected ones that remain offered or were typed. */
    private void statusItems(MultiSelectComboBox<String> field, List<String> offered) {
        List<String> clientCodes = clientStatuses(command());
        Set<String> keep = new LinkedHashSet<>();
        for (String code : field.getSelectedItems())
            if (offered.contains(code) || !clientCodes.contains(code)) keep.add(code);
        List<String> items = new ArrayList<>(offered);
        for (String code : keep) if (!items.contains(code)) items.add(code);
        field.setItems(items);
        field.select(keep);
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
        String query = identifier.isVisible() ? identifier() : "";
        java.net.URI base;
        try {
            base =
                    EppConnectionService.rdapServiceBase(
                            rdapType.getValue(), query, rdapBaseUrl.getValue());
        } catch (IllegalArgumentException invalid) {
            base = null;
        }
        return "GET "
                + rdapType.getValue()
                + (query.isEmpty() ? "" : "/" + query)
                + (base == null ? " · адрес через IANA bootstrap" : " · " + base);
    }

    /** Local Russian and Kazakh transliteration; nothing is sent to the server. */
    void showTransliteration() {
        String source = FormExamples.value(transliterationInput);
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
        Ui.alert(note, false);
    }

    void error(String text) {
        note.setText(text);
        note.getElement().setAttribute("role", "alert");
        Ui.alert(note, true);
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

    /** Clears field values while preserving the selected command group and operation. */
    void clear() {
        boolean wasChanging = changing;
        changing = true;
        identifier.clear();
        domainMutationForm.clearValues();
        contactMutationForm.clearValues();
        hostForm.clearValues();
        clearInputs();
        configureYears(command());
        note("");
        send.setEnabled(false);
        changing = wasChanging;
    }

    /** Client-settable statuses of RFC 5731–5733 for the object of the command. */
    private static List<String> clientStatuses(String command) {
        if (command.startsWith("domain:"))
            return List.of(
                    "clientDeleteProhibited",
                    "clientHold",
                    "clientRenewProhibited",
                    "clientTransferProhibited",
                    "clientUpdateProhibited");
        if (command.startsWith("contact:"))
            return List.of(
                    "clientDeleteProhibited", "clientTransferProhibited", "clientUpdateProhibited");
        return List.of("clientDeleteProhibited", "clientUpdateProhibited");
    }

    /** A status typed by hand joins the list, so registry-specific codes stay possible. */
    private static void addCustomStatus(MultiSelectComboBox<String> field, String typed) {
        String code = typed == null ? "" : typed.trim();
        if (code.isEmpty()) return;
        List<String> items = new java.util.ArrayList<>(field.getListDataView().getItems().toList());
        if (!items.contains(code)) items.add(code);
        java.util.Set<String> selected = new java.util.LinkedHashSet<>(field.getSelectedItems());
        selected.add(code);
        field.setItems(items);
        field.select(selected);
    }

    private void clearInputs() {
        addStatus.clear();
        removeStatus.clear();
        currentExpiration.clear();
        authInfo.clear();
        transferAuthRoid.clear();
        accountItems.clear();
        transliterationInput.clear();
        transliterationResult.clear();
        rdapType.setValue("domain");
        rdapBaseUrl.clear();
        signature.clearValues();
        clearPasswords();
    }
}
