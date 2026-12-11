package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H5;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Fields specific to domain create, update and restore, grouped into titled sections. */
final class DomainMutationForm extends FormLayout {
    private final Runnable changed;
    private final H5 ownerSection = Ui.section("Владелец и доступ");
    private final H5 nameserverSection = Ui.section("Серверы имён");
    private final H5 contactSection = Ui.section("Контакты");
    private final H5 purposeSection = Ui.section("Сайт и расположение сервера");
    private final LiveComboBox registrant = new LiveComboBox("ID владельца");
    private final IntegerSlider years = new IntegerSlider("Период регистрации", 1, 10);
    private final Button loadNameservers = new Button("Загрузить текущие NS");
    private Runnable onLoadNameservers = () -> {};
    private final TextField nameservers = new TextField("Серверы имён (NS)");
    private final Select<String> nameserverMode = new Select<>();
    private final TextArea hostAttributes = new TextArea("Серверы имён с IP (hostAttr)");
    private final LiveComboBox admin = new LiveComboBox("Административный контакт");
    private final LiveComboBox tech = new LiveComboBox("Технический контакт");
    private final LiveComboBox billing = new LiveComboBox("Платёжный контакт");
    private final PasswordField authInfo = new PasswordField("Код доступа (authInfo)");
    private final Button generateAuthInfo = Ui.authInfo(authInfo);
    private final TextField addNameservers = new TextField("Добавить NS");
    private final TextField removeNameservers = new TextField("Снять NS");
    private final TextArea addHostAttributes = new TextArea("Добавить NS с IP (hostAttr)");
    private final TextArea removeHostAttributes = new TextArea("Снять NS с IP (hostAttr)");
    private final TextField addContacts = new TextField("Добавить контакты");
    private final TextField removeContacts = new TextField("Снять контакты");
    private final TextField a2 = new TextField("Назначение сайта");
    private final TextField srvStreet = new TextField("Улица и дом");
    private final TextField srvCity = new TextField("Город");
    private final TextField srvProvince = new TextField("Область");
    private final DnssecFields dnssec = new DnssecFields(this::notifyChanged);
    private final H5 restoreSection = Ui.section("Восстановление");
    private final Select<String> restoreAction = new Select<>();
    private final TextArea restorePreData = new TextArea("Данные до удаления");
    private final TextArea restorePostData = new TextArea("Данные после восстановления");
    private final TextField restoreDeletedAt = new TextField("Время удаления (UTC)");
    private final TextField restoreRestoredAt = new TextField("Время восстановления (UTC)");
    private final TextField restoreReason = new TextField("Причина восстановления");
    private final TextArea restoreStatement1 = new TextArea("Подтверждение 1");
    private final TextArea restoreStatement2 = new TextArea("Подтверждение 2");
    private final TextArea restoreOther = new TextArea("Дополнительные сведения");

    private boolean configuring;
    private String operation = "";
    private Map<String, String> defaults = Map.of();

    DomainMutationForm(Runnable changed) {
        this.changed = changed;
        configureResponsive();
        for (TextField field : fields()) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> notifyChanged());
        }
        // Contact-ID fields: free text stays valid, the drop-down lists known contacts.
        for (LiveComboBox field : contactIds()) {
            field.setItems(List.of());
            field.setAllowCustomValue(true);
            field.addCustomValueSetListener(event -> setContactId(field, event.getDetail()));
            field.addValueChangeListener(event -> notifyChanged());
            field.onInput(this::notifyChanged);
        }
        admin.setHelperText("По умолчанию используется контакт владельца");
        tech.setHelperText("По умолчанию используется контакт владельца");
        years.setMinMaxVisible(true);
        // The label carries the value, so no bubble has to cover the label.
        labelYears();
        years.addValueChangeListener(
                event -> {
                    labelYears();
                    notifyChanged();
                });
        authInfo.setValueChangeMode(ValueChangeMode.EAGER);
        authInfo.addValueChangeListener(event -> notifyChanged());
        nameserverMode.setLabel("Способ задания NS");
        nameserverMode.setItems("hostObj", "hostAttr");
        nameserverMode.setItemLabelGenerator(
                value ->
                        "hostAttr".equals(value)
                                ? "Имена и IP-адреса (hostAttr)"
                                : "Имена хостов (hostObj)");
        nameserverMode.setValue("hostObj");
        nameserverMode.addValueChangeListener(
                event -> {
                    updateNameserverVisibility();
                    notifyChanged();
                });
        restoreAction.setLabel("Действие восстановления");
        restoreAction.setItems("request", "report");
        restoreAction.setItemLabelGenerator(
                value ->
                        "report".equals(value)
                                ? "Отчёт о восстановлении"
                                : "Запрос восстановления");
        restoreAction.setValue("request");
        restoreAction.addValueChangeListener(
                event -> {
                    updateRestoreVisibility();
                    notifyChanged();
                });
        restoreDeletedAt.setPlaceholder("2026-10-23T09:00:00Z");
        restoreRestoredAt.setPlaceholder("2026-10-23T10:00:00Z");
        for (TextArea field : reportAreas()) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> notifyChanged());
        }
        for (TextArea field :
                new TextArea[] {hostAttributes, addHostAttributes, removeHostAttributes}) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.setPlaceholder(FormExamples.HOST_ATTRIBUTES);
            field.addValueChangeListener(event -> notifyChanged());
        }
        loadNameservers.addClickListener(event -> onLoadNameservers.run());
        loadNameservers.setTooltipText("Получить domain:info перед изменением NS");
        nameservers.setHelperText(
                "Делегирование требует двух различных NS. Регистрация без NS требует уточнения у реестра.");
        FormExamples.hint(hostAttributes, FormExamples.HOST_ATTRIBUTES);
        srvStreet.setHelperText("Адрес размещения оборудования сайта, обслуживающего домен.");
        FormExamples.hint(nameservers, FormExamples.NAMESERVERS);
        FormExamples.hint(registrant, FormExamples.CONTACT_ID);
        admin.setPlaceholder(FormExamples.CONTACT_ID);
        tech.setPlaceholder(FormExamples.CONTACT_ID);
        billing.setPlaceholder(FormExamples.CONTACT_ID);
        addNameservers.setPlaceholder(FormExamples.NAMESERVERS);
        removeNameservers.setPlaceholder(FormExamples.SECOND_HOST);
        FormExamples.hint(a2, FormExamples.PURPOSE);
        FormExamples.hint(srvStreet, FormExamples.STREET);
        FormExamples.hint(srvCity, FormExamples.CITY);
        FormExamples.hint(srvProvince, FormExamples.PROVINCE);
        restorePreData.setPlaceholder("Фактические данные домена до удаления");
        restorePostData.setPlaceholder("Фактические данные домена после восстановления");
        restoreReason.setPlaceholder("Фактическая причина восстановления");
        restoreStatement1.setPlaceholder("Подтверждение по требованиям реестра");
        restoreStatement2.setPlaceholder("Дополнительное подтверждение, если требуется");
        restoreOther.setPlaceholder("Дополнительная информация, если требуется");
        addContacts.setPlaceholder(FormExamples.CONTACT_ROLES);
        removeContacts.setPlaceholder("billing=" + FormExamples.CONTACT_ID);
        add(ownerSection, 2);
        add(registrant, years);
        add(authInfo, 2);
        add(nameserverSection, 2);
        add(nameserverMode, nameservers);
        add(hostAttributes, 2);
        add(loadNameservers, 2);
        add(addNameservers, removeNameservers, addHostAttributes, removeHostAttributes);
        add(contactSection, 2);
        add(admin, tech, billing, addContacts, removeContacts);
        add(purposeSection, 2);
        add(a2, 2);
        add(srvStreet, srvCity, srvProvince);
        add(dnssec, 2);
        add(restoreSection, 2);
        add(restoreAction, 2);
        add(restorePreData, 2);
        add(restorePostData, 2);
        add(restoreDeletedAt, restoreRestoredAt);
        add(restoreReason, 2);
        add(restoreStatement1, 2);
        add(restoreStatement2, 2);
        add(restoreOther, 2);
        configure("");
    }

    /** Shared form-grid rules of Ui.responsive, applied from a method, not the constructor body. */
    private void configureResponsive() {
        Ui.responsive(this);
    }

    void configure(String command) {
        configuring = true;
        operation = command;
        FormExamples.resetSecret(authInfo);
        clearFields();
        boolean create = "domain:create".equals(command);
        boolean update = "domain:update".equals(command);
        boolean restore = "domain:restore".equals(command);
        setVisible(create || update || restore);
        ownerSection.setVisible(create || update);
        nameserverSection.setVisible(create || update);
        contactSection.setVisible(create || update);
        purposeSection.setVisible(create || update);
        registrant.setVisible(create || update);
        registrant.setLabel(create ? "ID владельца" : "Новый ID владельца");
        years.setVisible(create);
        nameserverMode.setVisible(create);
        nameservers.setVisible(create);
        hostAttributes.setVisible(create);
        admin.setVisible(create);
        tech.setVisible(create);
        billing.setVisible(create);
        authInfo.setVisible(create || update);
        authInfo.setLabel(create ? "Код доступа (authInfo)" : "Новый код доступа (authInfo)");
        loadNameservers.setVisible(update);
        addNameservers.setVisible(update);
        removeNameservers.setVisible(update);
        addHostAttributes.setVisible(update);
        removeHostAttributes.setVisible(update);
        addContacts.setVisible(update);
        removeContacts.setVisible(update);
        a2.setVisible(create || update);
        srvStreet.setVisible(create || update);
        srvCity.setVisible(create || update);
        srvProvince.setVisible(create || update);
        dnssec.configure(command);
        restoreSection.setVisible(restore);
        restoreAction.setVisible(restore);
        if (create) {
            setContactId(
                    registrant,
                    defaultValue("registrant", defaults.getOrDefault("form.contact.id", "")));
            years.setValue(defaultYears());
            nameservers.setValue(defaultValue("nameservers"));
            authInfo.setValue(defaultValue("authInfo"));
            a2.setValue(defaultValue("purpose"));
            srvStreet.setValue(defaultValue("srvloc.street"));
            srvCity.setValue(defaultValue("srvloc.city"));
            srvProvince.setValue(defaultValue("srvloc.sp"));
            for (String contact : defaultValue("contacts").split(",")) {
                String entry = contact.trim();
                if (entry.isEmpty()) continue;
                String[] pair = entry.split("=", 2);
                if (pair.length == 1) {
                    setContactId(admin, entry);
                    setContactId(tech, entry);
                } else {
                    switch (pair[0].trim().toLowerCase(java.util.Locale.ROOT)) {
                        case "admin" -> setContactId(admin, pair[1].trim());
                        case "tech" -> setContactId(tech, pair[1].trim());
                        case "billing" -> setContactId(billing, pair[1].trim());
                        case "registrant" -> setContactId(registrant, pair[1].trim());
                        default -> {
                            /* Unsupported contact types are excluded from the form. */
                        }
                    }
                }
            }
        }
        updateNameserverVisibility();
        updateRestoreVisibility();
        updateRequirements();
        // Fields open empty; examples are placeholders and fill the request only while empty.
        if (create) FormExamples.generateSecret(authInfo);
        configuring = false;
    }

    void onLoadNameservers(Runnable action) {
        onLoadNameservers = action;
    }

    void setDefaults(Map<String, String> values) {
        defaults = Map.copyOf(values);
    }

    private String defaultValue(String key) {
        return defaults.getOrDefault("form.domain." + key, "");
    }

    private String defaultValue(String key, String fallback) {
        String value = defaultValue(key);
        return value.isBlank() ? fallback : value;
    }

    private void labelYears() {
        years.setLabel("Период регистрации: " + CommandCatalog.years(years.getValue()));
        Ui.requirement(years, false);
    }

    /**
     * The configured period kept within the slider; a value it cannot show falls back to one year.
     */
    private int defaultYears() {
        try {
            int value = Integer.parseInt(defaultValue("years", "1").trim());
            return value >= years.getMin() && value <= years.getMax() ? value : 1;
        } catch (NumberFormatException exception) {
            return 1;
        }
    }

    boolean ready() {
        return switch (operation) {
            case "domain:create" ->
                    !FormExamples.empty(registrant)
                            && !FormExamples.empty(authInfo)
                            && dnssec.ready();
            case "domain:update" ->
                    dnssec.ready()
                            && (!FormExamples.empty(registrant)
                                    || !authInfo.isEmpty()
                                    || !FormExamples.empty(addNameservers)
                                    || !FormExamples.empty(removeNameservers)
                                    || !addHostAttributes.isEmpty()
                                    || !removeHostAttributes.isEmpty()
                                    || !FormExamples.empty(addContacts)
                                    || !FormExamples.empty(removeContacts)
                                    || !FormExamples.empty(a2)
                                    || !FormExamples.empty(srvStreet)
                                    || !FormExamples.empty(srvCity)
                                    || !FormExamples.empty(srvProvince)
                                    || dnssec.changes());
            case "domain:restore" ->
                    !"report".equals(restoreAction.getValue())
                            || (!restorePreData.isEmpty()
                                    && !restorePostData.isEmpty()
                                    && !FormExamples.empty(restoreDeletedAt)
                                    && !FormExamples.empty(restoreRestoredAt)
                                    && !FormExamples.empty(restoreReason)
                                    && !restoreStatement1.isEmpty());
            default -> false;
        };
    }

    Map<String, String> values() {
        Map<String, String> result = new HashMap<>();
        result.put("domainRegistrant", value(registrant));
        result.put("domainYears", String.valueOf(years.getValue()));
        result.put("domainNameservers", FormExamples.value(nameservers));
        result.put("domainNameserverMode", nameserverMode.getValue());
        result.put("domainHostAttributes", FormExamples.value(hostAttributes));
        result.put("domainAdmin", value(admin));
        result.put("domainTech", value(tech));
        result.put("domainBilling", value(billing));
        result.put("domainAuthInfo", FormExamples.value(authInfo));
        result.put("domainAddNameservers", FormExamples.value(addNameservers));
        result.put("domainRemoveNameservers", FormExamples.value(removeNameservers));
        result.put("domainAddHostAttributes", addHostAttributes.getValue());
        result.put("domainRemoveHostAttributes", removeHostAttributes.getValue());
        result.put("domainAddContacts", FormExamples.value(addContacts));
        result.put("domainRemoveContacts", FormExamples.value(removeContacts));
        result.put("domainPurpose", FormExamples.value(a2));
        result.put("domainSrvStreet", FormExamples.value(srvStreet));
        result.put("domainSrvCity", FormExamples.value(srvCity));
        result.put("domainSrvProvince", FormExamples.value(srvProvince));
        result.put("domainRestoreAction", restoreAction.getValue());
        result.put("domainRestorePreData", restorePreData.getValue());
        result.put("domainRestorePostData", restorePostData.getValue());
        result.put("domainRestoreDeletedAt", FormExamples.value(restoreDeletedAt));
        result.put("domainRestoreRestoredAt", FormExamples.value(restoreRestoredAt));
        result.put("domainRestoreReason", FormExamples.value(restoreReason));
        result.put("domainRestoreStatement1", restoreStatement1.getValue());
        result.put("domainRestoreStatement2", restoreStatement2.getValue());
        result.put("domainRestoreOther", restoreOther.getValue());
        result.putAll(dnssec.values());
        return result;
    }

    void clearValues() {
        configure(operation);
    }

    private void clearFields() {
        for (TextField field : fields()) field.clear();
        for (LiveComboBox field : contactIds()) field.clear();
        for (TextArea field : reportAreas()) field.clear();
        hostAttributes.clear();
        addHostAttributes.clear();
        removeHostAttributes.clear();
        authInfo.clear();
        years.setValue(1);
        nameserverMode.setValue("hostObj");
        restoreAction.setValue("request");
    }

    private void updateNameserverVisibility() {
        boolean create = "domain:create".equals(operation);
        nameservers.setVisible(create && "hostObj".equals(nameserverMode.getValue()));
        hostAttributes.setVisible(create && "hostAttr".equals(nameserverMode.getValue()));
    }

    private void updateRestoreVisibility() {
        boolean report =
                "domain:restore".equals(operation) && "report".equals(restoreAction.getValue());
        for (TextArea field : reportAreas()) field.setVisible(report);
        restoreDeletedAt.setVisible(report);
        restoreRestoredAt.setVisible(report);
        restoreReason.setVisible(report);
        updateRequirements();
    }

    private TextArea[] reportAreas() {
        return new TextArea[] {
            restorePreData, restorePostData, restoreStatement1, restoreStatement2, restoreOther
        };
    }

    /**
     * Populates Registrant/Admin/Tech/Billing suggestions from current-session contact identifiers.
     */
    void suggest(List<String> contacts) {
        boolean wasConfiguring = configuring;
        configuring = true;
        try {
            for (LiveComboBox field : contactIds()) {
                field.suggestions(contacts);
            }
        } finally {
            configuring = wasConfiguring;
        }
    }

    private static void setContactId(LiveComboBox field, String value) {
        field.setValue(value == null || value.isEmpty() ? null : value);
    }

    private List<LiveComboBox> contactIds() {
        return List.of(registrant, admin, tech, billing);
    }

    /** ComboBox yields null when empty; the fields map must not carry null values. */
    private static String value(LiveComboBox field) {
        return FormExamples.value(field);
    }

    private void notifyChanged() {
        if (!configuring) {
            updateRequirements();
            changed.run();
        }
    }

    private void updateRequirements() {
        boolean create = "domain:create".equals(operation);
        boolean report =
                "domain:restore".equals(operation) && "report".equals(restoreAction.getValue());
        for (TextField field : fields()) Ui.requirement(field, false);
        for (LiveComboBox field : contactIds())
            Ui.requirement(field, field == registrant && create);
        Ui.requirement(authInfo, create);
        Ui.requirement(years, false);
        Ui.requirement(nameserverMode, false);
        for (TextArea field :
                new TextArea[] {hostAttributes, addHostAttributes, removeHostAttributes})
            Ui.requirement(field, false);
        Ui.requirement(restoreAction, true);
        for (TextArea field : reportAreas())
            Ui.requirement(field, report && field != restoreStatement2 && field != restoreOther);
        Ui.requirement(restoreDeletedAt, report);
        Ui.requirement(restoreRestoredAt, report);
        Ui.requirement(restoreReason, report);
        boolean address =
                !FormExamples.empty(srvStreet)
                        || !FormExamples.empty(srvCity)
                        || !FormExamples.empty(srvProvince);
        for (TextField field : new TextField[] {srvStreet, srvCity, srvProvince})
            Ui.requirement(field, address);
    }

    private TextField[] fields() {
        return new TextField[] {
            nameservers,
            addNameservers,
            removeNameservers,
            addContacts,
            removeContacts,
            a2,
            srvStreet,
            srvCity,
            srvProvince,
            restoreDeletedAt,
            restoreRestoredAt,
            restoreReason
        };
    }
}
