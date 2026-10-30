package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** secDNS fields of domain create and update: DS data, key data, maxSigLife and urgent. */
final class DnssecFields extends VerticalLayout {
    private final Runnable changed;
    private final Select<String> action = new Select<>();
    private final Select<String> createMode = new Select<>();
    private final TextField dsKeyTag = new TextField("DNSSEC DS: keyTag");
    private final TextField dsAlgorithm = new TextField("DNSSEC DS: algorithm");
    private final TextField dsDigestType = new TextField("DNSSEC DS: digestType");
    private final TextField dsDigest = new TextField("DNSSEC DS: digest (hex)");
    private final Checkbox dsIncludeKey = new Checkbox("Добавить keyData внутрь DS");
    private final TextField keyFlags = new TextField("DNSSEC keyData: flags (256 или 257)");
    private final TextField keyProtocol = new TextField("DNSSEC keyData: protocol");
    private final TextField keyAlgorithm = new TextField("DNSSEC keyData: algorithm");
    private final TextArea keyPublicKey = new TextArea("DNSSEC keyData: pubKey (Base64)");
    private final TextField maxSigLife = new TextField("DNSSEC maxSigLife (секунд, необязательно)");
    private final Checkbox urgent = new Checkbox("Срочное изменение DNSSEC (urgent)");

    private String operation = "";

    DnssecFields(Runnable changed) {
        this.changed = changed;
        setPadding(false);
        setWidthFull();
        for (TextField field : fields()) {
            field.setWidthFull();
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed.run());
        }
        createMode.setLabel("DNSSEC при создании");
        createMode.setItems("none", "ds", "key");
        createMode.setItemLabelGenerator(
                value ->
                        switch (value) {
                            case "ds" -> "DS data";
                            case "key" -> "Key data";
                            default -> "Без DNSSEC";
                        });
        createMode.setValue("none");
        createMode.setWidthFull();
        createMode.addValueChangeListener(event -> modeChanged());
        action.setLabel("DNSSEC при обновлении");
        action.setItems("keep", "add", "rem", "add-key", "rem-key", "remall", "life");
        action.setItemLabelGenerator(
                value ->
                        switch (value) {
                            case "add" -> "Добавить DS";
                            case "rem" -> "Снять DS";
                            case "remall" -> "Снять все DS";
                            case "add-key" -> "Добавить keyData";
                            case "rem-key" -> "Снять keyData";
                            case "life" -> "Изменить maxSigLife";
                            default -> "Не менять";
                        });
        action.setValue("keep");
        action.setWidthFull();
        action.addValueChangeListener(event -> modeChanged());
        dsIncludeKey.addValueChangeListener(event -> modeChanged());
        urgent.addValueChangeListener(event -> changed.run());
        keyPublicKey.setWidthFull();
        keyPublicKey.setValueChangeMode(ValueChangeMode.EAGER);
        keyPublicKey.addValueChangeListener(event -> changed.run());
        add(
                createMode,
                action,
                dsKeyTag,
                dsAlgorithm,
                dsDigestType,
                dsDigest,
                dsIncludeKey,
                keyFlags,
                keyProtocol,
                keyAlgorithm,
                keyPublicKey,
                maxSigLife,
                urgent);
    }

    /** Clears the fields; create and update start from the usual algorithm 13 values. */
    void configure(String command) {
        operation = command;
        for (TextField field : fields()) field.clear();
        keyPublicKey.clear();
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
        if (ds && (dsKeyTag.isEmpty() || dsDigest.isEmpty())) return false;
        if ((key(mode) || (ds && dsIncludeKey.getValue())) && keyPublicKey.isEmpty()) return false;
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
        boolean keyFields = key(mode) || (ds && dsIncludeKey.getValue());
        keyFlags.setVisible(keyFields);
        keyProtocol.setVisible(keyFields);
        keyAlgorithm.setVisible(keyFields);
        keyPublicKey.setVisible(keyFields);
        maxSigLife.setVisible(!"none".equals(mode) && !"keep".equals(mode));
        urgent.setVisible("domain:update".equals(operation) && !"keep".equals(mode));
    }

    private static boolean ds(String mode) {
        return "ds".equals(mode) || "add".equals(mode) || "rem".equals(mode);
    }

    private static boolean key(String mode) {
        return "key".equals(mode) || "add-key".equals(mode) || "rem-key".equals(mode);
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
