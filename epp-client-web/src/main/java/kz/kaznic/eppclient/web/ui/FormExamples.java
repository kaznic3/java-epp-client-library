package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;

/** Visible input examples for the client's forms; filling them never sends a request. */
final class FormExamples {
    static final String CONTACT_ID = "CONTACT001";
    static final String PERSON = "Ivanov Ivan Ivanovich";
    static final String ORGANIZATION = "TOO Ivanov";
    static final String STREET = "Rymbeka Iliasheva st., 47";
    static final String STREET_EXTRA = "Abay avenue, office 12";
    static final String STREET_LAST = "Building 2, apartment 5";
    static final String CITY = "Semey";
    static final String PROVINCE = "Abay";
    static final String POSTAL_CODE = "071400";
    static final String COUNTRY = "KZ";
    static final String PHONE = "+77051234567";
    static final String EMAIL = "ivanov@example.com";
    static final String DOMAIN = "example.kz";
    static final String HOST = "ns1." + DOMAIN;
    static final String SECOND_HOST = "ns2." + DOMAIN;
    static final String IPV4 = "192.0.2.1";
    static final String SECOND_IPV4 = "192.0.2.2";
    static final String IPV6 = "2001:db8::1";
    static final String SECOND_IPV6 = "2001:db8::2";
    static final String NAMESERVERS = HOST + ", " + SECOND_HOST;
    static final String HOST_ATTRIBUTES =
            HOST + ";v4=" + IPV4 + "\n" + SECOND_HOST + ";v4=" + SECOND_IPV4;
    static final String CONTACT_ROLES = "admin=" + CONTACT_ID + ", tech=" + CONTACT_ID;
    static final String MESSAGE_ID = "12345";
    static final String PURPOSE = "Company website";
    static final String TRANSLITERATION = "Иванов Иван Иванович, Семей, улица Абая, 47";
    static final String LEGEND =
            "* — обязательные поля. Введённое значение заменяет образец; при пустом поле в запросе используется образец.";
    private static final String ATTRIBUTE = "data-input-example";

    private FormExamples() {}

    private record GeneratedSecret(String value) {}

    static void resetSecret(PasswordField field) {
        ComponentUtil.setData(field, GeneratedSecret.class, null);
    }

    /**
     * Stores a generated secret for request preparation while leaving an empty field unchanged. The
     * placeholder indicates that the request will use the generated value.
     */
    static void generateSecret(PasswordField field) {
        String secret = field.isEmpty() ? AuthInfoGenerator.generate() : field.getValue();
        ComponentUtil.setData(field, GeneratedSecret.class, new GeneratedSecret(secret));
    }

    static String value(PasswordField field) {
        GeneratedSecret saved = ComponentUtil.getData(field, GeneratedSecret.class);
        return field.isEnabled() && field.isVisible() && field.isEmpty() && saved != null
                ? saved.value()
                : field.getValue();
    }

    static boolean empty(PasswordField field) {
        return value(field).isEmpty();
    }

    static void hint(TextField field, String example) {
        field.setPlaceholder(example);
        register(field, example);
    }

    static void hint(TextArea field, String example) {
        field.setPlaceholder(example);
        register(field, example);
    }

    static void hint(LiveComboBox field, String example) {
        field.setPlaceholder(example);
        register(field, example);
    }

    /** Refreshes an example after an input-type change while preserving the entered value. */
    static void update(LiveComboBox field, String example) {
        hint(field, example);
    }

    private static void register(Component field, String example) {
        field.getElement().setAttribute(ATTRIBUTE, example);
    }

    private static String fallback(Component field, String input) {
        String example = field.getElement().getAttribute(ATTRIBUTE);
        for (Component current = field;
                current != null;
                current = current.getParent().orElse(null)) {
            if (!current.isVisible()) return input;
        }
        return input.isBlank() && example != null ? example : input;
    }

    static String value(TextField field) {
        return field.isEnabled() ? fallback(field, field.getValue()) : field.getValue();
    }

    static String value(TextArea field) {
        return field.isEnabled() ? fallback(field, field.getValue()) : field.getValue();
    }

    static String value(LiveComboBox field) {
        return field.isEnabled() ? fallback(field, field.inputText()) : field.inputText();
    }

    static boolean empty(TextField field) {
        return value(field).isBlank();
    }

    static boolean empty(LiveComboBox field) {
        return value(field).isBlank();
    }
}
