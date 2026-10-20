package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

/** Contact create/update fields, including KazNIC residence details. */
final class ContactMutationForm extends VerticalLayout {
    private static final String PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!#$%&*+-=?";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Runnable changed;
    private final Span hint = new Span();
    private final TextField name = new TextField("Имя физического лица");
    private final TextField organization = new TextField("Организация");
    private final TextField street = new TextField("Улица, строка 1");
    private final TextField street2 = new TextField("Улица, строка 2");
    private final TextField street3 = new TextField("Улица, строка 3");
    private final TextField city = new TextField("Город");
    private final TextField province = new TextField("Область");
    private final TextField postalCode = new TextField("Почтовый индекс");
    private final TextField country = new TextField("Страна (ISO-2)");
    private final TextField voice = new TextField("Телефон (+7.7011234567)");
    private final TextField fax = new TextField("Факс");
    private final TextField email = new TextField("Email");
    private final PasswordField authInfo = new PasswordField("authInfo контакта");
    private final Button generateAuthInfo = new Button("Сгенерировать authInfo");
    private final Select<String> transliteration = new Select<>();
    private final Checkbox preserveLocal = new Checkbox("Сохранить кириллицу в postalInfo loc");
    private final TextField residenceCountry = new TextField("Residence Details: страна");
    private final TextField residenceType = new TextField("Residence Details: тип (IIN/BIN)");
    private final TextField residenceValue = new TextField("Residence Details: номер документа");
    private final Checkbox hideVoiceEmail = new Checkbox("Скрыть телефон и email (disclose)");

    private String operation = "";
    private boolean configuring;

    ContactMutationForm(Runnable changed) {
        this.changed = changed;
        setPadding(false);
        setWidthFull();
        hint.getStyle().set("color", "#f2ba72");
        for (TextField field : fields()) {
            field.setWidthFull();
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> notifyChanged());
        }
        authInfo.setWidthFull();
        authInfo.setValueChangeMode(ValueChangeMode.EAGER);
        authInfo.addValueChangeListener(event -> notifyChanged());
        generateAuthInfo.addClickListener(event -> authInfo.setValue(generatePassword()));
        transliteration.setLabel("Транслитерация int");
        transliteration.setItems("AUTO", "RU", "KK");
        transliteration.setItemLabelGenerator(
                value ->
                        switch (value) {
                            case "RU" -> "Русская таблица";
                            case "KK" -> "Казахская таблица";
                            default -> "Определить автоматически";
                        });
        transliteration.setWidthFull();
        transliteration.addValueChangeListener(event -> notifyChanged());
        preserveLocal.addValueChangeListener(event -> notifyChanged());
        hideVoiceEmail.addValueChangeListener(event -> notifyChanged());
        residenceValue.setHelperText("Пусто = не передавать Residence Details");
        add(
                hint,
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
                authInfo,
                generateAuthInfo,
                transliteration,
                preserveLocal,
                residenceCountry,
                residenceType,
                residenceValue,
                hideVoiceEmail);
        configure("");
    }

    void configure(String command) {
        configuring = true;
        operation = command;
        clearFields();
        boolean create = "contact:create".equals(command);
        boolean update = "contact:update".equals(command);
        setVisible(create || update);
        authInfo.setLabel(create ? "authInfo контакта" : "Новый authInfo (пусто = оставить)");
        country.setLabel(create ? "Страна (ISO-2)" : "Страна (при изменении postalInfo)");
        hint.setText(
                switch (command) {
                    case "contact:create" ->
                            "Укажите имя или организацию. Для будущего registrant заполните Residence Details. Кириллица автоматически транслитерируется в int. testepp.nic.kz отклоняет create с кириллическим postalInfo loc (2005), поэтому loc выключен по умолчанию.";
                    case "contact:update" ->
                            "Пустые поля остаются без изменений. Если меняете имя, организацию или адрес, заполните весь postalInfo. Для registrant смена имени, организации и IIN/BIN может быть запрещена реестром.";
                    default -> "";
                });
        country.setValue("KZ");
        residenceCountry.setValue("KZ");
        residenceType.setValue("IIN");
        transliteration.setValue("AUTO");
        preserveLocal.setValue(false);
        configuring = false;
    }

    boolean ready() {
        return switch (operation) {
            case "contact:create" ->
                    (!name.isEmpty() || !organization.isEmpty())
                            && !street.isEmpty()
                            && !city.isEmpty()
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
                            || !email.isEmpty()
                            || !authInfo.isEmpty()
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
        result.put("contactEmail", email.getValue());
        result.put("contactAuthInfo", authInfo.getValue());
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
            residenceType,
            residenceValue
        };
    }

    private void notifyChanged() {
        if (!configuring) changed.run();
    }

    private static String generatePassword() {
        StringBuilder value = new StringBuilder(20);
        for (int index = 0; index < 20; index++)
            value.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        return value.toString();
    }
}
