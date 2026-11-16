package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.formlayout.FormLayout;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.AccountInfo;
import kz.newt.eppclient.kaznic.v2026.Transliterator;
import kz.newt.eppclient.web.session.SessionHandles;

/**
 * Upper panel: operation tabs of the selected group, the fields of the selected command and the OK
 * footer, which stays visible while long forms scroll. It knows which inputs a command needs but
 * never talks to the server.
 */
final class CommandForm extends VerticalLayout {
    private final Runnable onChange;

    private final Tabs operations = new Tabs();
    private final Map<String, Tab> operationTabs = new LinkedHashMap<>();
    private final FormHint hint = new FormHint();
    private final LiveComboBox identifier = new LiveComboBox("Имя домена");
    private SessionHandles handles;
    private final TextField addStatus = new TextField("Добавить статусы (через запятую)");
    private final TextField removeStatus = new TextField("Снять статусы (через запятую)");
    private final TextField currentExpiration = new TextField("Текущий exDate (YYYY-MM-DD)");
    private final IntegerSlider years = new IntegerSlider("Период", 0, 10);
    private final Select<TransferAction> transferAction = new Select<>();
    private final Select<DomainInfo.Hosts> infoHosts = new Select<>();
    private final PasswordField authInfo = new PasswordField("authInfo домена");
    private final TextField transferAuthRoid =
            new TextField("ROID прежнего владельца authInfo (необязательно)");
    private final CheckboxGroup<AccountInfo.Item> accountItems = new CheckboxGroup<>();
    private final DomainMutationForm domainMutationForm = new DomainMutationForm(this::changed);
    private final ContactMutationForm contactMutationForm = new ContactMutationForm(this::changed);
    private final HostForm hostForm = new HostForm(this::changed);
    private final PasswordField newPassword = new PasswordField("Новый пароль (6–16 символов)");
    private final PasswordField confirmPassword = new PasswordField("Повторите новый пароль");
    private final TextArea transliterationInput = new TextArea("Текст для транслитерации");
    private final TextArea transliterationResult = new TextArea("Результат");
    private final Select<String> rdapType = new Select<>();
    private final TextField rdapBaseUrl = new TextField("RDAP base URL (HTTPS; пусто = IANA)");
    private final SignatureForm signature;
    private final Span note = Ui.secondary(new Span());
    private final Button send = new Button("OK");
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

        operations.setWidthFull();
        // Compact tabs, so all nine domain operations fit a half-width panel.
        operations.addThemeVariants(TabsVariant.SMALL);
        operations.addSelectedChangeListener(
                event -> {
                    // Rebuilding the tabs selects one too; only a click switches the command.
                    if (event.isFromClient() && event.getSelectedTab() != null)
                        selectOperation(event.getSelectedTab().getLabel());
                });

        identifier.setPlaceholder("Имя домена");
        identifier.setClearButtonVisible(true);
        // Vaadin refuses setValue before any items are set; the lists fill in suggest(...).
        identifier.setItems(List.of());
        identifier.addValueChangeListener(event -> changed());
        identifier.onInput(this::changed);
        identifier.setAllowCustomValue(true);
        identifier.addCustomValueSetListener(event -> setIdentifier(event.getDetail()));
        for (TextField field :
                new TextField[] {addStatus, removeStatus, currentExpiration, transferAuthRoid}) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed());
        }
        addStatus.setPlaceholder("clientRenewProhibited");
        removeStatus.setPlaceholder("clientTransferProhibited");
        currentExpiration.setPlaceholder("2027-10-16");
        years.setMinMaxVisible(true);
        years.addValueChangeListener(
                event -> {
                    labelYears();
                    changed();
                });
        transferAction.setLabel("Действие трансфера");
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
        transliterationInput.setMinHeight("6rem");
        transliterationInput.addValueChangeListener(event -> changed());
        transliterationResult.setReadOnly(true);
        rdapType.setLabel("Тип RDAP-запроса");
        rdapType.setItems("domain", "nameserver", "entity", "domains", "help");
        rdapType.setRenderer(Ui.twoLines(type -> type, CommandCatalog::describeRdap));
        rdapType.setItemLabelGenerator(type -> type);
        rdapType.setValue("domain");
        rdapType.addValueChangeListener(event -> changed());
        rdapBaseUrl.setValueChangeMode(ValueChangeMode.EAGER);
        rdapBaseUrl.setPlaceholder("Адрес RDAP-сервера");
        rdapBaseUrl.addValueChangeListener(event -> changed());

        // Pairs share a row when the panel is wide enough; long inputs take the whole row.
        FormLayout fields = Ui.form();
        fields.add(identifier, 2);
        fields.add(
                addStatus,
                removeStatus,
                currentExpiration,
                years,
                transferAction,
                infoHosts,
                authInfo,
                transferAuthRoid);
        fields.add(accountItems, 2);
        fields.add(newPassword, confirmPassword);
        fields.add(transliterationInput, 2);
        fields.add(transliterationResult, 2);
        fields.add(rdapType, rdapBaseUrl);
        VerticalLayout body =
                new VerticalLayout(
                        hint, fields, domainMutationForm, contactMutationForm, hostForm, signature);
        body.setWidthFull();
        Scroller scroller = Ui.scroller(body);
        scroller.setWidthFull();
        scroller.setMinHeight("0");

        VerticalLayout head = new VerticalLayout(operations);
        head.setWidthFull();
        head.setPadding(true);
        head.getStyle().set("padding-bottom", "0");

        note.getElement().setAttribute("aria-live", "polite");
        send.addThemeVariants(ButtonVariant.PRIMARY);
        send.setEnabled(false);
        send.addClickListener(event -> onSend.run());
        prepareAgain.setTooltipText("Сформировать запрос заново с новым clTRID");
        prepareAgain.addClickListener(event -> onPrepareAgain.run());
        HorizontalLayout footer = new HorizontalLayout(note, prepareAgain, send);
        footer.setWidthFull();
        footer.setPadding(true);
        footer.setAlignItems(Alignment.CENTER);
        footer.expand(note);
        add(head, scroller, footer);
        expand(scroller);
    }

    /** Field listeners stay quiet while the form itself rearranges fields. */
    void onLoadNameservers(Runnable action) {
        domainMutationForm.onLoadNameservers(action);
    }

    private void changed() {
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
        identifier.setPlaceholder(CommandCatalog.identifierPlaceholder(selected));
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
        addStatus.setPlaceholder(
                "domain:status".equals(command)
                        ? "clientRenewProhibited"
                        : "clientDeleteProhibited");
        removeStatus.setPlaceholder("clientUpdateProhibited");
        currentExpiration.setVisible("domain:renew".equals(command));
        configureYears(command);
        // Every transfer form starts from the read-only query, never a leftover request.
        transferAction.setValue(TransferAction.QUERY);
        transferAction.setVisible(transferCommand);
        infoHosts.setVisible("domain:info".equals(command));
        authInfo.setVisible(
                transferCommand || "domain:info".equals(command) || "contact:info".equals(command));
        authInfo.setLabel(command.startsWith("contact:") ? "authInfo контакта" : "authInfo домена");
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
        send.getElement()
                .setAttribute(
                        "aria-label",
                        "OK".equals(send.getText()) ? "Отправить форму" : send.getText());
        send.setVisible(!"tools:translit".equals(command));
        prepareAgain.setVisible(xmlCommand());
        hint.setText(CommandCatalog.hintFor(command));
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

    void refreshIdentifierVisibility() {
        identifier.setVisible(needsIdentifier());
    }

    String identifier() {
        // An empty ComboBox yields null, not "", and Map.copyOf(fields) rejects null values.
        return identifier.inputText();
    }

    /** Fills the identifier field; its listener refreshes the request preview automatically. */
    void setIdentifier(String value) {
        identifier.setValue(value == null || value.isEmpty() ? null : value);
    }

    /**
     * Shows the handles this session has seen for the current group in the identifier drop-down.
     * The typed text stays the value; the drop-down opens over it on demand.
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
                ? "В этом сеансе объекты ещё не открывались"
                : "Объекты этого сеанса: " + suggestions.size();
    }

    /** Which required input is empty, or an empty string when the command can be built. */
    String missingInput() {
        String command = command();
        if (identifier.isVisible() && identifier.inputEmpty())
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
        if ("tools:sign-send".equals(command) && !signature.ready())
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
                && !hostForm.hasChanges()) return "Укажите хотя бы одно изменение хоста";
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
        fields.put("addStatus", addStatus.getValue());
        fields.put("removeStatus", removeStatus.getValue());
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
                + (identifier.isVisible() ? "/" + identifier() : "")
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

    /** Forgets every value, e.g. on logout; the selected group and command stay. */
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
