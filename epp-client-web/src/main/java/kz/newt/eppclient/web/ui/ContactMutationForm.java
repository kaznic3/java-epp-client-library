package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.Map;
import kz.newt.eppclient.web.session.PhoneNumbers;

/** Contact create/update fields in titled sections, including KazNIC residence details. */
final class ContactMutationForm extends FormLayout {
    private final Runnable changed;
    private final FormHint hint = new FormHint();
    private final TextField name = new TextField("Имя физического лица");
    private final TextField organization = new TextField("Организация");
    private final TextField street = new TextField("Улица, строка 1");
    private final TextField street2 = new TextField("Улица, строка 2");
    private final TextField street3 = new TextField("Улица, строка 3");
    private final TextField city = new TextField("Город");
    private final TextField province = new TextField("Область");
    private final TextField postalCode = new TextField("Почтовый индекс");
    private final TextField country = new TextField("Страна (ISO-2)");
    private final TextField voice = new TextField("Телефон");
    private final TextField fax = new TextField("Факс");
    private final Checkbox clearFax = new Checkbox("Удалить факс");
    private final TextField email = new TextField("Email");
    private final PasswordField authInfo = new PasswordField("authInfo контакта");
    private final Checkbox clearAuthInfo = new Checkbox("Удалить authInfo (contact:null)");
    private final Button generateAuthInfo = new Button(VaadinIcon.MAGIC.create());
    private final Select<String> transliteration = new Select<>();
    private final Checkbox preserveLocal = new Checkbox("Сохранить кириллицу в postalInfo loc");
    private final TextField residenceCountry = new TextField("Residence Details: страна");

    private final Select<String> residenceType = new Select<>();
    private final TextField residenceValue = new TextField("Residence Details: номер документа");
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
        authInfo.setValueChangeMode(ValueChangeMode.EAGER);
        authInfo.addValueChangeListener(event -> notifyChanged());
        generateAuthInfo.addThemeVariants(ButtonVariant.TERTIARY);
        generateAuthInfo.setTooltipText("Сгенерировать authInfo");
        generateAuthInfo.setAriaLabel("Сгенерировать authInfo");
        generateAuthInfo.addClickListener(event -> authInfo.setValue(AuthInfoGenerator.generate()));
        authInfo.setSuffixComponent(generateAuthInfo);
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
        transliteration.setLabel("Транслитерация int");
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
        residenceType.setLabel("Residence Details: тип");
        residenceType.setItems("IIN", "BIN");
        residenceType.addValueChangeListener(event -> notifyChanged());
        residenceValue.setHelperText("Пусто = не передавать Residence Details");
        add(hint, 2);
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
        add(authInfo);
        add(clearAuthInfo, 2);
        add(Ui.section("Транслитерация"), 2);
        add(transliteration);
        add(preserveLocal, 2);
        add(Ui.section("Residence Details"), 2);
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
        clearFields();
        boolean create = "contact:create".equals(command);
        boolean update = "contact:update".equals(command);
        setVisible(create || update);
        clearFax.setVisible(update);
        clearAuthInfo.setVisible(update);
        authInfo.setLabel(create ? "authInfo контакта" : "Новый authInfo (пусто = оставить)");
        country.setLabel(create ? "Страна (ISO-2)" : "Страна (при изменении postalInfo)");
        hint.setText(
                switch (command) {
                    case "contact:create" ->
                            "Укажите имя или организацию. Для будущего registrant заполните"
                                    + " Residence Details. Кириллица автоматически транслитерируется в"
                                    + " int. testepp.nic.kz отклоняет create с кириллическим postalInfo"
                                    + " loc (2005), поэтому loc выключен по умолчанию.";
                    case "contact:update" ->
                            "Пустые поля остаются без изменений. Если меняете имя, организацию или"
                                    + " адрес, заполните весь postalInfo. Для registrant смена имени,"
                                    + " организации и IIN/BIN может быть запрещена реестром.";
                    default -> "";
                });
        country.setValue("KZ");
        residenceCountry.setValue("KZ");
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
            country.setValue(defaultValue("country", "KZ"));
            voice.setValue(PhoneNumbers.display(defaultValue("voice")));
            fax.setValue(PhoneNumbers.display(defaultValue("fax")));
            email.setValue(defaultValue("email"));
            authInfo.setValue(defaultValue("authInfo"));
            residenceCountry.setValue(defaultValue("residence.country", "KZ"));
            residenceType.setValue(
                    defaultValue(
                            "residence.externalIdType", organization.isEmpty() ? "IIN" : "BIN"));
            residenceValue.setValue(defaultValue("residence.externalIdValue"));
        }
        updateRequirements();
        configuring = false;
    }

    void setDefaults(Map<String, String> values) {
        defaults = Map.copyOf(values);
    }

    /**
     * A phone field typed the way people write numbers: 8 701…, +7 701… or 7 701…. The helper shows
     * the value that goes into the XML; leaving the field tidies it to +7 701 123 45 67.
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
                    epp.isEmpty() ? "Как удобно: 8 701…, +7 701… или 7 701…" : "В XML: " + epp);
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
                    (!name.isEmpty() || !organization.isEmpty())
                            && !street.isEmpty()
                            && !city.isEmpty()
                            && !country.isEmpty()
                            && !email.isEmpty()
                            && !authInfo.isEmpty();
            case "contact:update" ->
                    !name.isEmpty()
                            || !organization.isEmpty()
                            || !street.isEmpty()
                            || !street2.isEmpty()
                            || !street3.isEmpty()
                            || !city.isEmpty()
                            || !province.isEmpty()
                            || !postalCode.isEmpty()
                            || !voice.isEmpty()
                            || !fax.isEmpty()
                            || clearFax.getValue()
                            || !email.isEmpty()
                            || !authInfo.isEmpty()
                            || clearAuthInfo.getValue()
                            || !residenceValue.isEmpty()
                            || hideVoiceEmail.getValue();
            default -> false;
        };
    }

    Map<String, String> values() {
        Map<String, String> result = new HashMap<>();
        result.put("contactName", name.getValue());
        result.put("contactOrganization", organization.getValue());
        result.put("contactStreet", street.getValue());
        result.put("contactStreet2", street2.getValue());
        result.put("contactStreet3", street3.getValue());
        result.put("contactCity", city.getValue());
        result.put("contactProvince", province.getValue());
        result.put("contactPostalCode", postalCode.getValue());
        result.put("contactCountry", country.getValue());
        result.put("contactVoice", voice.getValue());
        result.put("contactFax", fax.getValue());
        result.put("contactClearFax", Boolean.toString(clearFax.getValue()));
        result.put("contactEmail", email.getValue());
        result.put("contactAuthInfo", authInfo.getValue());
        result.put("contactClearAuthInfo", Boolean.toString(clearAuthInfo.getValue()));
        result.put("contactTransliteration", transliteration.getValue());
        result.put("contactPreserveLocal", Boolean.toString(preserveLocal.getValue()));
        result.put("contactResidenceCountry", residenceCountry.getValue());
        result.put("contactResidenceType", residenceType.getValue());
        result.put("contactResidenceValue", residenceValue.getValue());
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
                                .anyMatch(field -> !field.isEmpty());
        for (TextField field : fields()) Ui.requirement(field, false);
        Ui.requirement(name, postal && organization.isEmpty());
        Ui.requirement(organization, postal && name.isEmpty());
        name.setHelperText("Имя или организация: достаточно одного поля");
        Ui.requirement(street, postal);
        Ui.requirement(city, postal);
        Ui.requirement(country, postal);
        Ui.requirement(email, create);
        Ui.requirement(authInfo, create);
        boolean residence = !residenceValue.isEmpty();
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
