package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H5;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Fields specific to domain create, update and restore, grouped into titled sections. */
final class DomainMutationForm extends FormLayout {
    private final Runnable changed;
    private final FormHint hint = new FormHint();
    private final H5 ownerSection = Ui.section("Регистрация");
    private final H5 nameserverSection = Ui.section("Серверы имён");
    private final H5 contactSection = Ui.section("Контакты");
    private final H5 purposeSection = Ui.section("Назначение и адрес сервера");
    private final ComboBox<String> registrant = new ComboBox<>("Registrant ID");
    private final IntegerSlider years = new IntegerSlider("Период регистрации", 1, 10);
    private final TextField nameservers = new TextField("NS через запятую");
    private final Select<String> nameserverMode = new Select<>();
    private final TextArea hostAttributes = new TextArea("NS hostAttr (по одному в строке)");
    private final ComboBox<String> admin = new ComboBox<>("Admin ID (пусто = registrant)");
    private final ComboBox<String> tech = new ComboBox<>("Tech ID (пусто = registrant)");
    private final ComboBox<String> billing = new ComboBox<>("Billing ID (необязательно)");
    private final PasswordField authInfo = new PasswordField("authInfo домена");
    private final Button generateAuthInfo = new Button(VaadinIcon.MAGIC.create());
    private final TextField addNameservers = new TextField("Добавить NS через запятую");
    private final TextField removeNameservers = new TextField("Снять NS через запятую");
    private final TextArea addHostAttributes =
            new TextArea("Добавить NS hostAttr (по одному в строке)");
    private final TextArea removeHostAttributes =
            new TextArea("Снять NS hostAttr (по одному в строке)");
    private final TextField addContacts = new TextField("Добавить контакты type=id, ...");
    private final TextField removeContacts = new TextField("Снять контакты type=id, ...");
    private final TextField purpose = new TextField("Цель регистрации (purpose)");
    private final TextField srvStreet = new TextField("Адрес сервера: улица");
    private final TextField srvCity = new TextField("Адрес сервера: город");
    private final TextField srvProvince = new TextField("Адрес сервера: область");
    private final DnssecFields dnssec = new DnssecFields(this::notifyChanged);
    private final Select<String> restoreAction = new Select<>();
    private final TextArea restorePreData = new TextArea("Данные до удаления (preData)");
    private final TextArea restorePostData = new TextArea("Данные после восстановления (postData)");
    private final TextField restoreDeletedAt = new TextField("Время удаления (delTime, UTC)");
    private final TextField restoreRestoredAt =
            new TextField("Время восстановления (resTime, UTC)");
    private final TextField restoreReason = new TextField("Причина восстановления (resReason)");
    private final TextArea restoreStatement1 = new TextArea("Заявление 1 (statement)");
    private final TextArea restoreStatement2 = new TextArea("Заявление 2 (необязательно)");
    private final TextArea restoreOther = new TextArea("Дополнительно (other, необязательно)");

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
        for (ComboBox<String> field : contactIds()) {
            field.setItems(List.of());
            field.setAllowCustomValue(true);
            field.addCustomValueSetListener(event -> setContactId(field, event.getDetail()));
            field.addValueChangeListener(event -> notifyChanged());
        }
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
        generateAuthInfo.addThemeVariants(ButtonVariant.TERTIARY);
        generateAuthInfo.setTooltipText("Сгенерировать authInfo");
        generateAuthInfo.setAriaLabel("Сгенерировать authInfo");
        generateAuthInfo.addClickListener(event -> authInfo.setValue(AuthInfoGenerator.generate()));
        authInfo.setSuffixComponent(generateAuthInfo);
        nameserverMode.setLabel("Способ задания NS");
        nameserverMode.setItems("hostObj", "hostAttr");
        nameserverMode.setItemLabelGenerator(
                value ->
                        "hostAttr".equals(value)
                                ? "Имя и IP-адреса (hostAttr)"
                                : "Существующие хосты (hostObj)");
        nameserverMode.setValue("hostObj");
        nameserverMode.addValueChangeListener(
                event -> {
                    updateNameserverVisibility();
                    notifyChanged();
                });
        restoreAction.setLabel("Действие RGP");
        restoreAction.setItems("request", "report");
        restoreAction.setItemLabelGenerator(
                value -> "report".equals(value) ? "Отчёт после запроса" : "Запрос восстановления");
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
            field.setPlaceholder("ns1.example.kz;v4=192.0.2.1;v6=2001:db8::1");
            field.addValueChangeListener(event -> notifyChanged());
        }
        nameservers.setPlaceholder("ns1.example.kz, ns2.example.kz");
        addContacts.setPlaceholder("admin=CONTACT1, tech=CONTACT2");
        removeContacts.setPlaceholder("billing=CONTACT3");
        add(hint, 2);
        add(ownerSection, 2);
        add(registrant, years, authInfo);
        add(nameserverSection, 2);
        add(nameserverMode, nameservers);
        add(hostAttributes, 2);
        add(addNameservers, removeNameservers, addHostAttributes, removeHostAttributes);
        add(contactSection, 2);
        add(admin, tech, billing, addContacts, removeContacts);
        add(purposeSection, 2);
        add(purpose, 2);
        add(srvStreet, srvCity, srvProvince);
        add(dnssec, 2);
        add(restoreAction);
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
        clearFields();
        boolean create = "domain:create".equals(command);
        boolean update = "domain:update".equals(command);
        boolean restore = "domain:restore".equals(command);
        setVisible(create || update || restore);
        ownerSection.setVisible(create || update);
        ownerSection.setText(create ? "Регистрация" : "Владелец и authInfo");
        nameserverSection.setVisible(create || update);
        contactSection.setVisible(create || update);
        purposeSection.setVisible(create || update);
        registrant.setVisible(create || update);
        registrant.setLabel(create ? "Registrant ID" : "Новый registrant ID (пусто = оставить)");
        years.setVisible(create);
        nameserverMode.setVisible(create);
        nameservers.setVisible(create);
        hostAttributes.setVisible(create);
        admin.setVisible(create);
        tech.setVisible(create);
        billing.setVisible(create);
        authInfo.setVisible(create || update);
        authInfo.setLabel(create ? "authInfo домена" : "Новый authInfo (пусто = оставить)");
        addNameservers.setVisible(update);
        removeNameservers.setVisible(update);
        addHostAttributes.setVisible(update);
        removeHostAttributes.setVisible(update);
        addContacts.setVisible(update);
        removeContacts.setVisible(update);
        purpose.setVisible(create || update);
        srvStreet.setVisible(create || update);
        srvCity.setVisible(create || update);
        srvProvince.setVisible(create || update);
        dnssec.configure(command);
        restoreAction.setVisible(restore);
        if (create) {
            setContactId(
                    registrant,
                    defaultValue("registrant", defaults.getOrDefault("demo.contact.id", "")));
            years.setValue(defaultYears());
            nameservers.setValue(defaultValue("nameservers"));
            authInfo.setValue(defaultValue("authInfo"));
            purpose.setValue(defaultValue("purpose"));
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
                            /* Keep unsupported contact types out of the form. */
                        }
                    }
                }
            }
        }
        hint.setText(
                switch (command) {
                    case "domain:create" ->
                            "Registrant и контакты должны существовать. Пустые admin/tech берутся"
                                    + " из registrant. DNSSEC заполняйте целиком.";
                    case "domain:update" ->
                            "Укажите только изменения. Контакты вводите как type=id; для srvloc"
                                    + " заполните все три поля.";
                    case "domain:restore" ->
                            "Сначала отправьте request для домена в redemptionPeriod. После"
                                    + " перехода в pendingRestore отправьте report; время укажите в"
                                    + " UTC, например 2026-10-23T10:00:00Z.";
                    default -> "";
                });
        updateNameserverVisibility();
        updateRestoreVisibility();
        configuring = false;
    }

    void setDefaults(Map<String, String> values) {
        defaults = Map.copyOf(values);
    }

    private String defaultValue(String key) {
        return defaults.getOrDefault("demo.domain." + key, "");
    }

    private String defaultValue(String key, String fallback) {
        String value = defaultValue(key);
        return value.isBlank() ? fallback : value;
    }

    private void labelYears() {
        years.setLabel("Период регистрации: " + CommandCatalog.years(years.getValue()));
    }

    /** The demo period kept within the slider; a value it cannot show falls back to one year. */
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
            case "domain:create" -> !registrant.isEmpty() && !authInfo.isEmpty() && dnssec.ready();
            case "domain:update" ->
                    dnssec.ready()
                            && (!registrant.isEmpty()
                                    || !authInfo.isEmpty()
                                    || !addNameservers.isEmpty()
                                    || !removeNameservers.isEmpty()
                                    || !addHostAttributes.isEmpty()
                                    || !removeHostAttributes.isEmpty()
                                    || !addContacts.isEmpty()
                                    || !removeContacts.isEmpty()
                                    || !purpose.isEmpty()
                                    || !srvStreet.isEmpty()
                                    || !srvCity.isEmpty()
                                    || !srvProvince.isEmpty()
                                    || dnssec.changes());
            case "domain:restore" ->
                    !"report".equals(restoreAction.getValue())
                            || (!restorePreData.isEmpty()
                                    && !restorePostData.isEmpty()
                                    && !restoreDeletedAt.isEmpty()
                                    && !restoreRestoredAt.isEmpty()
                                    && !restoreReason.isEmpty()
                                    && !restoreStatement1.isEmpty());
            default -> false;
        };
    }

    Map<String, String> values() {
        Map<String, String> result = new HashMap<>();
        result.put("domainRegistrant", value(registrant));
        result.put("domainYears", String.valueOf(years.getValue()));
        result.put("domainNameservers", nameservers.getValue());
        result.put("domainNameserverMode", nameserverMode.getValue());
        result.put("domainHostAttributes", hostAttributes.getValue());
        result.put("domainAdmin", value(admin));
        result.put("domainTech", value(tech));
        result.put("domainBilling", value(billing));
        result.put("domainAuthInfo", authInfo.getValue());
        result.put("domainAddNameservers", addNameservers.getValue());
        result.put("domainRemoveNameservers", removeNameservers.getValue());
        result.put("domainAddHostAttributes", addHostAttributes.getValue());
        result.put("domainRemoveHostAttributes", removeHostAttributes.getValue());
        result.put("domainAddContacts", addContacts.getValue());
        result.put("domainRemoveContacts", removeContacts.getValue());
        result.put("domainPurpose", purpose.getValue());
        result.put("domainSrvStreet", srvStreet.getValue());
        result.put("domainSrvCity", srvCity.getValue());
        result.put("domainSrvProvince", srvProvince.getValue());
        result.put("domainRestoreAction", restoreAction.getValue());
        result.put("domainRestorePreData", restorePreData.getValue());
        result.put("domainRestorePostData", restorePostData.getValue());
        result.put("domainRestoreDeletedAt", restoreDeletedAt.getValue());
        result.put("domainRestoreRestoredAt", restoreRestoredAt.getValue());
        result.put("domainRestoreReason", restoreReason.getValue());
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
        for (ComboBox<String> field : contactIds()) field.clear();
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
    }

    private TextArea[] reportAreas() {
        return new TextArea[] {
            restorePreData, restorePostData, restoreStatement1, restoreStatement2, restoreOther
        };
    }

    /** Shows the contacts this session has seen in the Registrant/Admin/Tech/Billing drop-downs. */
    void suggest(List<String> contacts) {
        boolean wasConfiguring = configuring;
        configuring = true;
        try {
            for (ComboBox<String> field : contactIds()) {
                String previous = field.getValue();
                field.setItems(contacts);
                if (!Objects.equals(previous, field.getValue())) field.setValue(previous);
            }
        } finally {
            configuring = wasConfiguring;
        }
    }

    private static void setContactId(ComboBox<String> field, String value) {
        field.setValue(value == null || value.isEmpty() ? null : value);
    }

    private List<ComboBox<String>> contactIds() {
        return List.of(registrant, admin, tech, billing);
    }

    /** ComboBox yields null when empty; the fields map must not carry null values. */
    private static String value(ComboBox<String> field) {
        String value = field.getValue();
        return value == null ? "" : value;
    }

    private void notifyChanged() {
        if (!configuring) changed.run();
    }

    private TextField[] fields() {
        return new TextField[] {
            nameservers,
            addNameservers,
            removeNameservers,
            addContacts,
            removeContacts,
            purpose,
            srvStreet,
            srvCity,
            srvProvince,
            restoreDeletedAt,
            restoreRestoredAt,
            restoreReason
        };
    }
}
