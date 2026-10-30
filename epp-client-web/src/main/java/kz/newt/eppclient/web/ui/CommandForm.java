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
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.AccountInfo;
import kz.newt.eppclient.kaznic.v2026.Transliterator;

/**
 * Middle panel: command pills of the selected group, the fields of the selected command and the OK
 * footer. It knows which inputs a command needs but never talks to the server.
 */
final class CommandForm extends VerticalLayout {
    private final Runnable onChange;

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
    private final HostForm hostForm = new HostForm(this::changed);
    private final PasswordField newPassword = new PasswordField("Новый пароль (6–16 символов)");
    private final PasswordField confirmPassword = new PasswordField("Повторите новый пароль");
    private final TextArea transliterationInput = new TextArea("Текст для транслитерации");
    private final TextArea transliterationResult = new TextArea("Результат");
    private final Select<String> rdapType = new Select<>();
    private final TextField rdapBaseUrl = new TextField("RDAP base URL (HTTPS; пусто = IANA)");
    private final SignatureForm signature;
    private final Span hint = new Span();
    private final Span note = new Span();
    private final Button send = new Button("OK");
    private final Button prepareAgain = new Button("Новый запрос");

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
                    addStatus, removeStatus, currentExpiration, years, transferAuthRoid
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
                        hostForm,
                        newPassword,
                        confirmPassword,
                        transliterationInput,
                        transliterationResult,
                        rdapType,
                        rdapBaseUrl,
                        signature,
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

    /** Whether the XML view may resend the request of the current command as is. */
    boolean xmlCommand() {
        return CommandCatalog.xmlCommand(command());
    }

    /** Switches the group without notifying; the caller builds the first preview. */
    void selectGroup(String selected) {
        changing = true;
        group = selected;
        title.setText(CommandCatalog.title(selected));
        identifier.clear();
        if ("domain".equals(selected))
            identifier.setValue(defaults.getOrDefault("demo.domain.name", ""));
        else if ("contact".equals(selected))
            identifier.setValue(defaults.getOrDefault("demo.contact.id", ""));
        operation = CommandCatalog.firstOperation(selected);
        renderPills();
        identifier.setLabel(CommandCatalog.identifierLabel(group, operation));
        identifier.setPlaceholder(CommandCatalog.identifierPlaceholder(selected));
        identifier.setVisible(needsIdentifier());
        configureFields();
        changing = false;
    }

    private void selectOperation(String selected) {
        if (selected.equals(operation)) return;
        operation = selected;
        markPills();
        configureFields();
        identifier.setLabel(CommandCatalog.identifierLabel(group, selected));
        changed();
        focusIdentifierIfEmpty();
    }

    /** Rebuilds the command pills for a new group; within a group only the marker moves. */
    private void renderPills() {
        pills.removeAll();
        pillButtons.clear();
        for (String value : CommandCatalog.operationsFor(group)) {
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
        if ("domain:renew".equals(command)) years.setValue("1");
        if ("domain:transfer".equals(command)) years.setValue("0");
        hint.setText(CommandCatalog.hintFor(command));
        hint.setVisible(!hint.getText().isBlank());
        changing = wasChanging;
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
        hostForm.clearValues();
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
        signature.clearValues();
        clearPasswords();
    }
}
