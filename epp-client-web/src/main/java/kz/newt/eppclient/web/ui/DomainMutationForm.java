package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.Map;

/** Fields specific to domain create, update and restore. */
final class DomainMutationForm extends VerticalLayout {
    private final Runnable changed;
    private final Span hint = new Span();
    private final TextField registrant = new TextField("Registrant ID");
    private final TextField years = new TextField("Период регистрации (лет)");
    private final TextField nameservers = new TextField("NS через запятую");
    private final Select<String> nameserverMode = new Select<>();
    private final TextArea hostAttributes = new TextArea("NS hostAttr (по одному в строке)");
    private final TextField admin = new TextField("Admin ID (пусто = registrant)");
    private final TextField tech = new TextField("Tech ID (пусто = registrant)");
    private final TextField billing = new TextField("Billing ID (необязательно)");
    private final PasswordField authInfo = new PasswordField("authInfo домена");
    private final Button generateAuthInfo = new Button("Сгенерировать authInfo");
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
        setPadding(false);
        setWidthFull();
        for (TextField field : fields()) {
            field.setWidthFull();
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> notifyChanged());
        }
        authInfo.setWidthFull();
        authInfo.setValueChangeMode(ValueChangeMode.EAGER);
        authInfo.addValueChangeListener(event -> notifyChanged());
        generateAuthInfo.addClickListener(event -> authInfo.setValue(AuthInfoGenerator.generate()));
        nameserverMode.setLabel("Способ задания NS");
        nameserverMode.setItems("hostObj", "hostAttr");
        nameserverMode.setItemLabelGenerator(
                value ->
                        "hostAttr".equals(value)
                                ? "Имя и IP-адреса (hostAttr)"
                                : "Существующие хосты (hostObj)");
        nameserverMode.setValue("hostObj");
        nameserverMode.setWidthFull();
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
        restoreAction.setWidthFull();
        restoreAction.addValueChangeListener(
                event -> {
                    updateRestoreVisibility();
                    notifyChanged();
                });
        restoreDeletedAt.setPlaceholder("2026-10-23T09:00:00Z");
        restoreRestoredAt.setPlaceholder("2026-10-23T10:00:00Z");
        for (TextArea field : reportAreas()) {
            field.setWidthFull();
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> notifyChanged());
        }
        for (TextArea field :
                new TextArea[] {hostAttributes, addHostAttributes, removeHostAttributes}) {
            field.setWidthFull();
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.setPlaceholder("ns1.example.kz;v4=192.0.2.1;v6=2001:db8::1");
            field.addValueChangeListener(event -> notifyChanged());
        }
        nameservers.setPlaceholder("ns1.example.kz, ns2.example.kz");
        addContacts.setPlaceholder("admin=CONTACT1, tech=CONTACT2");
        removeContacts.setPlaceholder("billing=CONTACT3");
        add(
                hint,
                registrant,
                years,
                nameserverMode,
                nameservers,
                hostAttributes,
                admin,
                tech,
                billing,
                authInfo,
                generateAuthInfo,
                addNameservers,
                removeNameservers,
                addHostAttributes,
                removeHostAttributes,
                addContacts,
                removeContacts,
                purpose,
                srvStreet,
                srvCity,
                srvProvince,
                dnssec,
                restoreAction,
                restorePreData,
                restorePostData,
                restoreDeletedAt,
                restoreRestoredAt,
                restoreReason,
                restoreStatement1,
                restoreStatement2,
                restoreOther);
        configure("");
    }

    void configure(String command) {
        configuring = true;
        operation = command;
        clearFields();
        boolean create = "domain:create".equals(command);
        boolean update = "domain:update".equals(command);
        boolean restore = "domain:restore".equals(command);
        setVisible(create || update || restore);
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
        generateAuthInfo.setVisible(create || update);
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
            registrant.setValue(
                    defaultValue("registrant", defaults.getOrDefault("demo.contact.id", "")));
            years.setValue(defaultValue("years", "1"));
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
                    admin.setValue(entry);
                    tech.setValue(entry);
                } else {
                    switch (pair[0].trim().toLowerCase(java.util.Locale.ROOT)) {
                        case "admin" -> admin.setValue(pair[1].trim());
                        case "tech" -> tech.setValue(pair[1].trim());
                        case "billing" -> billing.setValue(pair[1].trim());
                        case "registrant" -> registrant.setValue(pair[1].trim());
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
                            "Registrant и контакты должны существовать. Пустые admin/tech берутся из registrant. DNSSEC заполняйте целиком.";
                    case "domain:update" ->
                            "Укажите только изменения. Контакты вводите как type=id; для srvloc заполните все три поля.";
                    case "domain:restore" ->
                            "Сначала отправьте request для домена в redemptionPeriod. После перехода в pendingRestore отправьте report; время укажите в UTC, например 2026-10-23T10:00:00Z.";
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
        result.put("domainRegistrant", registrant.getValue());
        result.put("domainYears", years.getValue());
        result.put("domainNameservers", nameservers.getValue());
        result.put("domainNameserverMode", nameserverMode.getValue());
        result.put("domainHostAttributes", hostAttributes.getValue());
        result.put("domainAdmin", admin.getValue());
        result.put("domainTech", tech.getValue());
        result.put("domainBilling", billing.getValue());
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
        for (TextArea field : reportAreas()) field.clear();
        hostAttributes.clear();
        addHostAttributes.clear();
        removeHostAttributes.clear();
        authInfo.clear();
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

    private void notifyChanged() {
        if (!configuring) changed.run();
    }

    private TextField[] fields() {
        return new TextField[] {
            registrant,
            years,
            nameservers,
            admin,
            tech,
            billing,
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
