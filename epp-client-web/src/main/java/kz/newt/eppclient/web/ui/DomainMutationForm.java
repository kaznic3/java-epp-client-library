package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

/** Fields specific to domain create, update and restore. */
final class DomainMutationForm extends VerticalLayout {
    private static final String PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!#$%&*+-=?";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Runnable changed;
    private final Span hint = new Span();
    private final TextField registrant = new TextField("Registrant ID");
    private final TextField years = new TextField("Период регистрации (лет)");
    private final TextField nameservers = new TextField("NS через запятую");
    private final TextField admin = new TextField("Admin ID (пусто = registrant)");
    private final TextField tech = new TextField("Tech ID (пусто = registrant)");
    private final TextField billing = new TextField("Billing ID (необязательно)");
    private final PasswordField authInfo = new PasswordField("authInfo домена");
    private final Button generateAuthInfo = new Button("Сгенерировать authInfo");
    private final TextField addNameservers = new TextField("Добавить NS через запятую");
    private final TextField removeNameservers = new TextField("Снять NS через запятую");
    private final TextField addContacts = new TextField("Добавить контакты type=id, ...");
    private final TextField removeContacts = new TextField("Снять контакты type=id, ...");
    private final TextField purpose = new TextField("Цель регистрации (purpose)");
    private final TextField srvStreet = new TextField("Адрес сервера: улица");
    private final TextField srvCity = new TextField("Адрес сервера: город");
    private final TextField srvProvince = new TextField("Адрес сервера: область");
    private final Select<String> dnssecAction = new Select<>();
    private final TextField dsKeyTag = new TextField("DNSSEC DS: keyTag");
    private final TextField dsAlgorithm = new TextField("DNSSEC DS: algorithm");
    private final TextField dsDigestType = new TextField("DNSSEC DS: digestType");
    private final TextField dsDigest = new TextField("DNSSEC DS: digest (hex)");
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
        generateAuthInfo.addClickListener(event -> authInfo.setValue(generatePassword()));
        dnssecAction.setLabel("DNSSEC при обновлении");
        dnssecAction.setItems("keep", "add", "rem", "remall");
        dnssecAction.setItemLabelGenerator(
                value ->
                        switch (value) {
                            case "add" -> "Добавить DS";
                            case "rem" -> "Снять DS";
                            case "remall" -> "Снять все DS";
                            default -> "Не менять";
                        });
        dnssecAction.setValue("keep");
        dnssecAction.setWidthFull();
        dnssecAction.addValueChangeListener(
                event -> {
                    updateDnssecVisibility();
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
        nameservers.setPlaceholder("ns1.example.kz, ns2.example.kz");
        addContacts.setPlaceholder("admin=CONTACT1, tech=CONTACT2");
        removeContacts.setPlaceholder("billing=CONTACT3");
        add(
                hint,
                registrant,
                years,
                nameservers,
                admin,
                tech,
                billing,
                authInfo,
                generateAuthInfo,
                addNameservers,
                removeNameservers,
                addContacts,
                removeContacts,
                purpose,
                srvStreet,
                srvCity,
                srvProvince,
                dnssecAction,
                dsKeyTag,
                dsAlgorithm,
                dsDigestType,
                dsDigest,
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
        nameservers.setVisible(create);
        admin.setVisible(create);
        tech.setVisible(create);
        billing.setVisible(create);
        authInfo.setVisible(create || update);
        authInfo.setLabel(create ? "authInfo домена" : "Новый authInfo (пусто = оставить)");
        generateAuthInfo.setVisible(create || update);
        addNameservers.setVisible(update);
        removeNameservers.setVisible(update);
        addContacts.setVisible(update);
        removeContacts.setVisible(update);
        purpose.setVisible(create || update);
        srvStreet.setVisible(create || update);
        srvCity.setVisible(create || update);
        srvProvince.setVisible(create || update);
        dnssecAction.setVisible(update);
        restoreAction.setVisible(restore);
        if (create) years.setValue("1");
        if (create || update) {
            dsAlgorithm.setValue("13");
            dsDigestType.setValue("2");
        }
        hint.setText(
                switch (command) {
                    case "domain:create" ->
                            "Registrant и контакты должны существовать. Пустые admin/tech берутся из registrant. DS заполняйте целиком либо оставьте пустым.";
                    case "domain:update" ->
                            "Укажите только изменения. Контакты вводите как type=id; для srvloc заполните все три поля.";
                    case "domain:restore" ->
                            "Сначала отправьте request для домена в redemptionPeriod. После перехода в pendingRestore отправьте report; время укажите в UTC, например 2026-10-23T10:00:00Z.";
                    default -> "";
                });
        updateDnssecVisibility();
        updateRestoreVisibility();
        configuring = false;
    }

    boolean ready() {
        return switch (operation) {
            case "domain:create" -> !registrant.isEmpty() && !authInfo.isEmpty();
            case "domain:update" ->
                    !registrant.isEmpty()
                            || !authInfo.isEmpty()
                            || !addNameservers.isEmpty()
                            || !removeNameservers.isEmpty()
                            || !addContacts.isEmpty()
                            || !removeContacts.isEmpty()
                            || !purpose.isEmpty()
                            || !srvStreet.isEmpty()
                            || !srvCity.isEmpty()
                            || !srvProvince.isEmpty()
                            || !"keep".equals(dnssecAction.getValue());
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
        result.put("domainAdmin", admin.getValue());
        result.put("domainTech", tech.getValue());
        result.put("domainBilling", billing.getValue());
        result.put("domainAuthInfo", authInfo.getValue());
        result.put("domainAddNameservers", addNameservers.getValue());
        result.put("domainRemoveNameservers", removeNameservers.getValue());
        result.put("domainAddContacts", addContacts.getValue());
        result.put("domainRemoveContacts", removeContacts.getValue());
        result.put("domainPurpose", purpose.getValue());
        result.put("domainSrvStreet", srvStreet.getValue());
        result.put("domainSrvCity", srvCity.getValue());
        result.put("domainSrvProvince", srvProvince.getValue());
        result.put("domainDnssecAction", dnssecAction.getValue());
        result.put("domainDsKeyTag", dsKeyTag.getValue());
        result.put("domainDsAlgorithm", dsAlgorithm.getValue());
        result.put("domainDsDigestType", dsDigestType.getValue());
        result.put("domainDsDigest", dsDigest.getValue());
        result.put("domainRestoreAction", restoreAction.getValue());
        result.put("domainRestorePreData", restorePreData.getValue());
        result.put("domainRestorePostData", restorePostData.getValue());
        result.put("domainRestoreDeletedAt", restoreDeletedAt.getValue());
        result.put("domainRestoreRestoredAt", restoreRestoredAt.getValue());
        result.put("domainRestoreReason", restoreReason.getValue());
        result.put("domainRestoreStatement1", restoreStatement1.getValue());
        result.put("domainRestoreStatement2", restoreStatement2.getValue());
        result.put("domainRestoreOther", restoreOther.getValue());
        return result;
    }

    void clearValues() {
        configure(operation);
    }

    private void clearFields() {
        for (TextField field : fields()) field.clear();
        for (TextArea field : reportAreas()) field.clear();
        authInfo.clear();
        dnssecAction.setValue("keep");
        restoreAction.setValue("request");
    }

    private void updateDnssecVisibility() {
        boolean visible =
                "domain:create".equals(operation)
                        || ("domain:update".equals(operation)
                                && ("add".equals(dnssecAction.getValue())
                                        || "rem".equals(dnssecAction.getValue())));
        dsKeyTag.setVisible(visible);
        dsAlgorithm.setVisible(visible);
        dsDigestType.setVisible(visible);
        dsDigest.setVisible(visible);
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
            dsKeyTag,
            dsAlgorithm,
            dsDigestType,
            dsDigest,
            restoreDeletedAt,
            restoreRestoredAt,
            restoreReason
        };
    }

    private static String generatePassword() {
        StringBuilder value = new StringBuilder(20);
        for (int index = 0; index < 20; index++)
            value.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        return value.toString();
    }
}
