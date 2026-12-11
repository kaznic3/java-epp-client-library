package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** secDNS fields of domain create and update: DS data, key data, maxSigLife and urgent. */
final class DnssecFields extends FormLayout {
    private final Runnable changed;
    private final Select<String> action = new Select<>();
    private final Select<String> createMode = new Select<>();
    private final TextField dsKeyTag = new TextField("Тег ключа (keyTag)");
    private final TextField dsAlgorithm = new TextField("Алгоритм DS");
    private final TextField dsDigestType = new TextField("Тип хеша (digestType)");
    private final java.util.List<ExtraDsRow> extraRows = new java.util.ArrayList<>();
    private final com.vaadin.flow.component.orderedlayout.VerticalLayout additionalDs =
            new com.vaadin.flow.component.orderedlayout.VerticalLayout();
    private final com.vaadin.flow.component.button.Button addDs =
            new com.vaadin.flow.component.button.Button("Добавить DS-запись");
    private final TextField dsDigest = new TextField("Хеш DS (hex)");
    private final Checkbox dsIncludeKey =
            new Checkbox("Включить ключ (keyData) в первую DS-запись");
    private final TextField keyFlags = new TextField("Флаги ключа (flags)");
    private final TextField keyProtocol = new TextField("Протокол ключа");
    private final TextField keyAlgorithm = new TextField("Алгоритм ключа");
    private final TextArea keyPublicKey = new TextArea("Публичный ключ (Base64)");
    private final TextField maxSigLife = new TextField("Срок подписи, секунд (maxSigLife)");
    private final Checkbox urgent = new Checkbox("Срочное изменение DNSSEC (urgent)");

    private String operation = "";

    /** Shared form-grid rules of Ui.responsive, applied from a method, not the constructor body. */
    private void configureResponsive() {
        Ui.responsive(this);
    }

    DnssecFields(Runnable changed) {
        this.changed = changed;
        configureResponsive();
        dsKeyTag.setPlaceholder("keyTag вашего ключа");
        dsDigest.setPlaceholder("Хеш из DS-записи вашего DNS-сервера");
        keyPublicKey.setPlaceholder("Публичный DNSKEY вашего домена в Base64");
        keyFlags.setHelperText("256 или 257 — по данным DNS-провайдера");
        maxSigLife.setPlaceholder("86400");
        for (TextField field : fields()) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed.run());
        }
        createMode.setLabel("DNSSEC при создании");
        createMode.setItems("none", "ds", "key");
        createMode.setItemLabelGenerator(
                value ->
                        switch (value) {
                            case "ds" -> "DS-записи";
                            case "key" -> "Публичные ключи (keyData)";
                            default -> "Без DNSSEC";
                        });
        createMode.setValue("none");
        createMode.addValueChangeListener(event -> modeChanged());
        action.setLabel("DNSSEC при обновлении");
        action.setItems("keep", "add", "rem", "add-key", "rem-key", "remall", "life");
        action.setItemLabelGenerator(
                value ->
                        switch (value) {
                            case "add" -> "Добавить DS";
                            case "rem" -> "Снять DS";
                            case "remall" -> "Снять все DS";
                            case "add-key" -> "Добавить ключ (keyData)";
                            case "rem-key" -> "Снять ключ (keyData)";
                            case "life" -> "Изменить срок подписи";
                            default -> "Не менять";
                        });
        action.setValue("keep");
        action.addValueChangeListener(event -> modeChanged());
        dsIncludeKey.addValueChangeListener(event -> modeChanged());
        urgent.addValueChangeListener(event -> changed.run());
        keyPublicKey.setValueChangeMode(ValueChangeMode.EAGER);
        keyPublicKey.addValueChangeListener(event -> changed.run());
        additionalDs.setPadding(false);
        additionalDs.setSpacing(false);
        additionalDs.getStyle().set("gap", ".65rem");
        addDs.addClickListener(
                event -> {
                    ExtraDsRow row =
                            new ExtraDsRow(
                                    changed,
                                    removed -> {
                                        extraRows.remove(removed);
                                        additionalDs.remove(removed);
                                        changed.run();
                                    });
                    extraRows.add(row);
                    additionalDs.add(row);
                    changed.run();
                });
        add(Ui.section("DNSSEC"), 2);
        Span help =
                new Span(
                        "DS-записи и ключи предоставляются DNS-провайдером. Поддержка алгоритмов и keyData требует подтверждения у реестра.");
        help.addClassName("epp-form-help");
        add(help, 2);
        add(createMode, action, maxSigLife);
        add(dsKeyTag, dsAlgorithm, dsDigestType);
        add(dsDigest, 2);
        add(additionalDs, 2);
        add(addDs, 2);
        add(dsIncludeKey, 2);
        add(keyFlags, keyProtocol, keyAlgorithm);
        add(keyPublicKey, 2);
        add(urgent, 2);
    }

    /** Clears the fields; create and update start from the usual algorithm 13 values. */
    void configure(String command) {
        operation = command;
        for (TextField field : fields()) field.clear();
        keyPublicKey.clear();
        extraRows.clear();
        additionalDs.removeAll();
        createMode.setValue("none");
        action.setValue("keep");
        dsIncludeKey.setValue(false);
        urgent.setValue(false);
        boolean create = "domain:create".equals(command);
        boolean update = "domain:update".equals(command);
        setVisible(create || update);
        action.setVisible(update);
        createMode.setVisible(create);
        if (create || update) {
            dsAlgorithm.setValue("13");
            dsDigestType.setValue("2");
            keyFlags.setValue("256");
            keyProtocol.setValue("3");
            keyAlgorithm.setValue("13");
        }
        updateVisibility();
    }

    /** Whether the chosen DNSSEC change has every field it needs. */
    boolean ready() {
        String mode = mode();
        boolean ds = ds(mode);
        if (ds
                && (dsKeyTag.isEmpty()
                        || dsAlgorithm.isEmpty()
                        || dsDigestType.isEmpty()
                        || dsDigest.isEmpty())) return false;
        if (ds && extraRows.stream().anyMatch(row -> !row.ready())) return false;
        if ((key(mode) || (ds && dsIncludeKey.getValue()))
                && (keyFlags.isEmpty()
                        || keyProtocol.isEmpty()
                        || keyAlgorithm.isEmpty()
                        || keyPublicKey.isEmpty())) return false;
        return !"life".equals(mode) || !maxSigLife.isEmpty();
    }

    /** Whether domain:update changes DNSSEC at all. */
    boolean changes() {
        return !"keep".equals(action.getValue());
    }

    Map<String, String> values() {
        Map<String, String> result = new HashMap<>();
        result.put("domainDnssecAction", action.getValue());
        result.put("domainDnssecCreateMode", createMode.getValue());
        result.put("domainDsKeyTag", dsKeyTag.getValue());
        result.put("domainDsAlgorithm", dsAlgorithm.getValue());
        result.put("domainDsDigestType", dsDigestType.getValue());
        result.put("domainDsDigest", dsDigest.getValue());
        result.put(
                "domainAdditionalDs",
                extraRows.stream()
                        .map(ExtraDsRow::value)
                        .collect(java.util.stream.Collectors.joining("\n")));
        result.put("domainDsIncludeKey", Boolean.toString(dsIncludeKey.getValue()));
        result.put("domainKeyFlags", keyFlags.getValue());
        result.put("domainKeyProtocol", keyProtocol.getValue());
        result.put("domainKeyAlgorithm", keyAlgorithm.getValue());
        result.put("domainKeyPublicKey", keyPublicKey.getValue());
        result.put("domainMaxSigLife", maxSigLife.getValue());
        result.put("domainDnssecUrgent", Boolean.toString(urgent.getValue()));
        return result;
    }

    private void modeChanged() {
        updateVisibility();
        changed.run();
    }

    private String mode() {
        return "domain:create".equals(operation) ? createMode.getValue() : action.getValue();
    }

    private void updateVisibility() {
        String mode = mode();
        boolean ds = ds(mode);
        dsKeyTag.setVisible(ds);
        dsAlgorithm.setVisible(ds);
        dsDigestType.setVisible(ds);
        dsDigest.setVisible(ds);
        dsIncludeKey.setVisible(ds);
        additionalDs.setVisible(ds);
        addDs.setVisible(ds);
        boolean keyFields = key(mode) || (ds && dsIncludeKey.getValue());
        keyFlags.setVisible(keyFields);
        keyProtocol.setVisible(keyFields);
        keyAlgorithm.setVisible(keyFields);
        keyPublicKey.setVisible(keyFields);
        maxSigLife.setVisible(!"none".equals(mode) && !"keep".equals(mode));
        urgent.setVisible("domain:update".equals(operation) && !"keep".equals(mode));
        for (TextField field : new TextField[] {dsKeyTag, dsAlgorithm, dsDigestType, dsDigest})
            Ui.requirement(field, ds);
        for (TextField field : new TextField[] {keyFlags, keyProtocol, keyAlgorithm})
            Ui.requirement(field, keyFields);
        Ui.requirement(keyPublicKey, keyFields);
        Ui.requirement(maxSigLife, "life".equals(mode));
        Ui.requirement(createMode, false);
        Ui.requirement(action, false);
        Ui.requirement(dsIncludeKey, false);
        Ui.requirement(urgent, false);
    }

    private static boolean ds(String mode) {
        return "ds".equals(mode) || "add".equals(mode) || "rem".equals(mode);
    }

    private static boolean key(String mode) {
        return "key".equals(mode) || "add-key".equals(mode) || "rem-key".equals(mode);
    }

    private static final class ExtraDsRow extends FormLayout {
        private final TextField tag = new TextField("Тег ключа (keyTag)");
        private final TextField algorithm = new TextField("Алгоритм DS");
        private final TextField type = new TextField("Тип хеша (digestType)");
        private final TextField digest = new TextField("Хеш DS (hex)");

        ExtraDsRow(Runnable changed, java.util.function.Consumer<ExtraDsRow> remove) {
            Ui.responsive(this);
            addClassName("epp-ds-row");
            tag.setPlaceholder("keyTag вашего ключа");
            digest.setPlaceholder("Хеш из DS-записи вашего DNS-сервера");
            algorithm.setValue("13");
            type.setValue("2");
            for (TextField field : List.of(tag, algorithm, type, digest)) {
                field.setValueChangeMode(ValueChangeMode.EAGER);
                field.addValueChangeListener(event -> changed.run());
                Ui.requirement(field, true);
            }
            var delete =
                    new com.vaadin.flow.component.button.Button(
                            "Удалить DS", event -> remove.accept(this));
            add(tag, algorithm, type);
            add(digest, 2);
            add(delete);
            setWidthFull();
        }

        boolean ready() {
            return !tag.isEmpty() && !algorithm.isEmpty() && !type.isEmpty() && !digest.isEmpty();
        }

        String value() {
            return tag.getValue().trim()
                    + " "
                    + algorithm.getValue().trim()
                    + " "
                    + type.getValue().trim()
                    + " "
                    + digest.getValue().replaceAll("\\s", "");
        }
    }

    private List<TextField> fields() {
        return List.of(
                dsKeyTag,
                dsAlgorithm,
                dsDigestType,
                dsDigest,
                keyFlags,
                keyProtocol,
                keyAlgorithm,
                maxSigLife);
    }
}
