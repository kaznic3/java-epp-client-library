package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.Map;
import kz.kaznic.eppclient.web.session.PhoneNumbers;

/** Contact create/update fields in titled sections, including .KZ registry residence details. */
final class ContactMutationForm extends FormLayout {
    private final Runnable changed;
    private final TextField name = new TextField("ФИО");
    private final TextField organization = new TextField("Организация");
    private final TextField street = new TextField("Улица и дом");
    private final TextField street2 = new TextField("Адрес, строка 2");
    private final TextField street3 = new TextField("Адрес, строка 3");
    private final TextField city = new TextField("Город");
    private final TextField province = new TextField("Область");
    private final TextField postalCode = new TextField("Почтовый индекс");
    private final TextField country = new TextField("Страна (ISO-2)");
    private final TextField voice = new TextField("Телефон");
    private final TextField fax = new TextField("Факс");
    private final Checkbox clearFax = new Checkbox("Удалить факс");
    private final TextField email = new TextField("Электронная почта");
    private final PasswordField authInfo = new PasswordField("Код доступа (authInfo)");
    private final Checkbox clearAuthInfo = new Checkbox("Удалить authInfo (contact:null)");
    private final Button generateAuthInfo = Ui.authInfo(authInfo);
    private final Select<String> transliteration = new Select<>();
    private final Checkbox preserveLocal = new Checkbox("Сохранить кириллицу в postalInfo loc");
    private final TextField residenceCountry = new TextField("Страна резидентства");

    private final Select<String> residenceType = new Select<>();
    private final TextField residenceValue = new TextField("ИИН / БИН");
    private final Checkbox hideVoiceEmail = new Checkbox("Скрыть телефон и email (disclose)");

    private String operation = "";
    private boolean configuring;
    private Map<String, String> defaults = Map.of();

    ContactMutationForm(Runnable changed) {
        this.changed = changed;
        configureResponsive();
        for (TextField field : fields()) {
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> notifyChanged());
        }
        phone(voice, VaadinIcon.PHONE);
        phone(fax, VaadinIcon.PHONE_LANDLINE);
        FormExamples.hint(name, FormExamples.PERSON);
        organization.setPlaceholder(FormExamples.ORGANIZATION);
        FormExamples.hint(street, FormExamples.STREET);
        street2.setPlaceholder(FormExamples.STREET_EXTRA);
        street3.setPlaceholder(FormExamples.STREET_LAST);
        FormExamples.hint(city, FormExamples.CITY);
        FormExamples.hint(province, FormExamples.PROVINCE);
        FormExamples.hint(postalCode, FormExamples.POSTAL_CODE);
        FormExamples.hint(country, FormExamples.COUNTRY);
        FormExamples.hint(voice, FormExamples.PHONE);
        fax.setPlaceholder(FormExamples.PHONE);
        FormExamples.hint(email, FormExamples.EMAIL);
        FormExamples.hint(residenceCountry, FormExamples.COUNTRY);
        residenceValue.setPlaceholder("Действительный ИИН или БИН: 12 цифр");
        authInfo.setValueChangeMode(ValueChangeMode.EAGER);
        authInfo.addValueChangeListener(event -> notifyChanged());
        clearFax.addValueChangeListener(
                event -> {
                    fax.setEnabled(!event.getValue());
                    if (event.getValue()) fax.clear();
                    notifyChanged();
                });
        clearAuthInfo.addValueChangeListener(
                event -> {
                    authInfo.setEnabled(!event.getValue());
                    generateAuthInfo.setEnabled(!event.getValue());
                    if (event.getValue()) authInfo.clear();
                    notifyChanged();
                });
        transliteration.setLabel("Таблица транслитерации");
        transliteration.setItems("AUTO", "RU", "KK");
        transliteration.setItemLabelGenerator(
                value ->
                        switch (value) {
                            case "RU" -> "Русская таблица";
                            case "KK" -> "Казахская таблица";
                            default -> "Определить автоматически";
                        });
        transliteration.addValueChangeListener(event -> notifyChanged());
        preserveLocal.addValueChangeListener(event -> notifyChanged());
        hideVoiceEmail.addValueChangeListener(event -> notifyChanged());
        residenceType.setLabel("Тип документа");
        residenceType.setItems("IIN", "BIN");
        residenceType.setItemLabelGenerator(value -> "BIN".equals(value) ? "БИН" : "ИИН");
        residenceType.addValueChangeListener(event -> notifyChanged());
        residenceValue.setHelperText("Требуется действительный номер из 12 цифр");
        add(Ui.section("Владелец"), 2);
        add(name, organization);
        add(Ui.section("Адрес"), 2);
        add(street, 2);
        add(street2, street3, city, province, postalCode, country);
        add(Ui.section("Связь"), 2);
        add(voice, fax, email);
        add(clearFax, 2);
        add(hideVoiceEmail, 2);
        add(Ui.section("Доступ"), 2);
        add(authInfo, 2);
        add(clearAuthInfo, 2);
        add(Ui.section("Транслитерация"), 2);
        add(transliteration);
        add(preserveLocal, 2);
        add(Ui.section("Резидентство"), 2);
        add(residenceCountry, residenceType, residenceValue);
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
        boolean create = "contact:create".equals(command);
        boolean update = "contact:update".equals(command);
        setVisible(create || update);
        clearFax.setVisible(update);
        clearAuthInfo.setVisible(update);
        authInfo.setLabel(create ? "Код доступа (authInfo)" : "Новый код доступа (authInfo)");
        country.setLabel("Страна (ISO-2)");
        // FormExamples supplies the KZ example when the country field is empty.
        residenceType.setValue("IIN");
        transliteration.setValue("AUTO");
        preserveLocal.setValue(false);
        if (create) {
            name.setValue(defaultValue("name"));
            organization.setValue(defaultValue("organization"));
            street.setValue(defaultValue("street1"));
            street2.setValue(defaultValue("street2"));
            street3.setValue(defaultValue("street3"));
            city.setValue(defaultValue("city"));
            province.setValue(defaultValue("province"));
            postalCode.setValue(defaultValue("postalCode"));
            country.setValue(defaultValue("country"));
            voice.setValue(PhoneNumbers.display(defaultValue("voice")));
            fax.setValue(PhoneNumbers.display(defaultValue("fax")));
            email.setValue(defaultValue("email"));
            authInfo.setValue(defaultValue("authInfo"));
            residenceCountry.setValue(defaultValue("residence.country"));
            residenceType.setValue(
                    defaultValue(
                            "residence.externalIdType",
                            FormExamples.empty(organization) ? "IIN" : "BIN"));
            residenceValue.setValue(defaultValue("residence.externalIdValue"));
        }
        // Fields open empty; examples are placeholders and fill the request only while empty.
        if (create) FormExamples.generateSecret(authInfo);
        updateRequirements();
        configuring = false;
    }

    void setDefaults(Map<String, String> values) {
        defaults = Map.copyOf(values);
    }

    /**
     * Accepts national and international telephone formats, including 8 701…, +7 701… and 7 701….
     * Helper text displays the EPP representation; blur normalizes the displayed value to +7 701
     * 123 45 67.
     */
    private void phone(TextField field, VaadinIcon icon) {
        field.setPrefixComponent(icon.create());
        field.setPlaceholder(PhoneNumbers.EXAMPLE);
        field.setAllowedCharPattern("[0-9+()\\-\\s.]");
        field.setManualValidation(true);
        field.addValueChangeListener(event -> describePhone(field));
        field.addBlurListener(
                event -> {
                    String tidy = PhoneNumbers.display(field.getValue());
                    if (!tidy.equals(field.getValue())) field.setValue(tidy);
                });
        describePhone(field);
    }

    private static void describePhone(TextField field) {
        try {
            String epp = PhoneNumbers.toEpp(field.getValue());
            field.setInvalid(false);
            field.setHelperText(
                    epp.isEmpty() ? "Форматы: 8 701…, +7 701… или 7 701…" : "В XML: " + epp);
        } catch (IllegalArgumentException unreadable) {
            String reason = unreadable.getMessage();
            field.setErrorMessage(Character.toUpperCase(reason.charAt(0)) + reason.substring(1));
            field.setInvalid(true);
        }
    }

    private String defaultValue(String key) {
        return defaults.getOrDefault("form.contact." + key, "");
    }

    private String defaultValue(String key, String fallback) {
        String value = defaultValue(key);
        return value.isBlank() ? fallback : value;
    }

    boolean ready() {
        return switch (operation) {
            case "contact:create" ->
                    (!FormExamples.empty(name) || !FormExamples.empty(organization))
                            && !FormExamples.empty(street)
                            && !FormExamples.empty(city)
                            && !FormExamples.empty(country)
                            && !FormExamples.empty(email)
                            && !FormExamples.empty(authInfo);
            case "contact:update" ->
                    !FormExamples.empty(name)
                            || !FormExamples.empty(organization)
                            || !FormExamples.empty(street)
                            || !FormExamples.empty(street2)
                            || !FormExamples.empty(street3)
                            || !FormExamples.empty(city)
                            || !FormExamples.empty(province)
                            || !FormExamples.empty(postalCode)
                            || !FormExamples.empty(voice)
                            || !FormExamples.empty(fax)
                            || clearFax.getValue()
                            || !FormExamples.empty(email)
                            || !authInfo.isEmpty()
                            || clearAuthInfo.getValue()
                            || !FormExamples.empty(residenceValue)
                            || hideVoiceEmail.getValue();
            default -> false;
        };
    }

    Map<String, String> values() {
        Map<String, String> result = new HashMap<>();
        result.put("contactName", FormExamples.value(name));
        result.put("contactOrganization", FormExamples.value(organization));
        result.put("contactStreet", FormExamples.value(street));
        result.put("contactStreet2", FormExamples.value(street2));
        result.put("contactStreet3", FormExamples.value(street3));
        result.put("contactCity", FormExamples.value(city));
        result.put("contactProvince", FormExamples.value(province));
        result.put("contactPostalCode", FormExamples.value(postalCode));
        result.put("contactCountry", FormExamples.value(country));
        result.put("contactVoice", FormExamples.value(voice));
        result.put("contactFax", FormExamples.value(fax));
        result.put("contactClearFax", Boolean.toString(clearFax.getValue()));
        result.put("contactEmail", FormExamples.value(email));
        result.put("contactAuthInfo", FormExamples.value(authInfo));
        result.put("contactClearAuthInfo", Boolean.toString(clearAuthInfo.getValue()));
        result.put("contactTransliteration", transliteration.getValue());
        result.put("contactPreserveLocal", Boolean.toString(preserveLocal.getValue()));
        result.put("contactResidenceCountry", FormExamples.value(residenceCountry));
        result.put("contactResidenceType", residenceType.getValue());
        result.put("contactResidenceValue", FormExamples.value(residenceValue));
        result.put("contactHideVoiceEmail", Boolean.toString(hideVoiceEmail.getValue()));
        return result;
    }

    void clearValues() {
        configure(operation);
    }

    private void clearFields() {
        for (TextField field : fields()) field.clear();
        authInfo.clear();
        clearFax.setValue(false);
        clearAuthInfo.setValue(false);
        hideVoiceEmail.setValue(false);
    }

    private TextField[] fields() {
        return new TextField[] {
            name,
            organization,
            street,
            street2,
            street3,
            city,
            province,
            postalCode,
            country,
            voice,
            fax,
            email,
            residenceCountry,
            residenceValue
        };
    }

    /** Postal and residence fields become mandatory only when that block is being sent. */
    private void updateRequirements() {
        boolean create = "contact:create".equals(operation);
        boolean postal =
                create
                        || java.util.stream.Stream.of(
                                        name,
                                        organization,
                                        street,
                                        street2,
                                        street3,
                                        city,
                                        province,
                                        postalCode)
                                .anyMatch(field -> !FormExamples.empty(field));
        for (TextField field : fields()) Ui.requirement(field, false);
        Ui.requirement(name, postal && FormExamples.empty(organization));
        Ui.requirement(organization, postal && FormExamples.empty(name));
        name.setHelperText("Имя или организация: достаточно одного поля");
        Ui.requirement(street, postal);
        Ui.requirement(city, postal);
        Ui.requirement(country, postal);
        Ui.requirement(email, create);
        Ui.requirement(authInfo, create);
        boolean residence = !FormExamples.empty(residenceValue);
        Ui.requirement(residenceCountry, residence);
        Ui.requirement(residenceType, residence);
        Ui.requirement(transliteration, false);
        for (Checkbox field :
                new Checkbox[] {clearFax, clearAuthInfo, preserveLocal, hideVoiceEmail})
            Ui.requirement(field, false);
    }

    private void notifyChanged() {
        if (!configuring) {
            updateRequirements();
            changed.run();
        }
    }
}
