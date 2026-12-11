package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.Autocomplete;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import java.io.IOException;
import java.util.Properties;
import java.util.function.Consumer;
import kz.kaznic.eppclient.web.session.AccountStore;

/**
 * Adds a saved account. Server, port, TLS and the other server settings start from {@code base}:
 * the selected account or a server template. An account without TLS is saved only after a cleartext
 * warning is confirmed.
 */
final class AccountDialog extends Dialog {
    private final TextField accountName = new TextField("Имя учётной записи");
    private final TextField login = new TextField("Логин");
    private final PasswordField password = new PasswordField("Пароль");
    private final TextField host = new TextField("Сервер");
    private final IntegerField port = new IntegerField("Порт");
    private final Checkbox tls = new Checkbox("TLS-соединение");
    private final Span status = new Span();

    /** Set once the user switches TLS: the choice is then kept when the server changes. */
    private boolean tlsChosen;

    AccountDialog(AccountStore accounts, Properties base, Consumer<String> onAdded) {
        setHeaderTitle("Новая учётная запись");
        setWidth("min(30rem, 92vw)");
        setDraggable(true);
        accountName.setAutofocus(true);
        accountName.setAutocomplete(Autocomplete.OFF);
        Ui.requirement(accountName, true);
        login.setAutocomplete(Autocomplete.OFF);
        password.setAutocomplete(Autocomplete.NEW_PASSWORD);
        port.setMin(1);
        port.setMax(65535);
        port.setStepButtonsVisible(false);
        port.setValue(AccountStore.DEFAULT_PORT);
        if (base != null) {
            host.setValue(base.getProperty("server.host", "").trim());
            try {
                String saved = base.getProperty("server.port", "").trim();
                if (!saved.isEmpty()) port.setValue(Integer.parseInt(saved));
            } catch (NumberFormatException ignored) {
                // Keeps the default port.
            }
        }
        tls.setValue(defaultTls(base));
        tls.addValueChangeListener(event -> tlsChosen |= event.isFromClient());
        // TLS settings of the selected account or template apply only to its own server: for
        // another server TLS is off unless switched on here.
        host.addValueChangeListener(
                event -> {
                    if (!tlsChosen) tls.setValue(defaultTls(base));
                });
        tls.setTooltipText("Без TLS — только для тестового сервера (OT&E)");
        tls.getElement().setAttribute("data-required", "false");
        status.getElement().setAttribute("aria-live", "polite");

        FormLayout content = Ui.form();
        content.add(accountName, 2);
        content.add(login, 2);
        content.add(password, 2);
        content.add(host, port);
        content.add(tls, 2);
        content.add(Ui.alert(status, true), 2);
        add(content);

        Button add =
                new Button(
                        "Добавить",
                        VaadinIcon.PLUS.create(),
                        event -> add(accounts, base, onAdded));
        add.addThemeVariants(ButtonVariant.PRIMARY);
        add.addClickShortcut(Key.ENTER);
        Button cancel = new Button("Отмена", event -> close());
        cancel.addThemeVariants(ButtonVariant.TERTIARY);
        getFooter().add(cancel, add);
    }

    private void add(AccountStore accounts, Properties base, Consumer<String> onAdded) {
        accountName.setInvalid(accountName.getValue().isBlank());
        accountName.setErrorMessage("Требуется имя учётной записи");
        login.setInvalid(login.getValue().isBlank());
        login.setErrorMessage("Требуется логин");
        password.setInvalid(password.isEmpty());
        password.setErrorMessage("Требуется пароль");
        host.setInvalid(host.getValue().isBlank());
        host.setErrorMessage("Требуется адрес сервера");
        port.setInvalid(port.getValue() == null || port.getValue() < 1 || port.getValue() > 65535);
        port.setErrorMessage("1–65535");
        if (accountName.isInvalid()
                || login.isInvalid()
                || password.isInvalid()
                || host.isInvalid()
                || port.isInvalid()) return;
        try {
            String name = login.getValue().trim();
            if (accounts.find(name) != null) {
                login.setErrorMessage("Учётная запись уже существует");
                login.setInvalid(true);
                return;
            }
            // The host may have changed without a value change event (Enter in the field).
            if (!tlsChosen) tls.setValue(defaultTls(base));
            Properties values =
                    AccountStore.configure(
                            base,
                            accountName.getValue(),
                            name,
                            password.getValue(),
                            host.getValue(),
                            port.getValue());
            AccountStore.tls(values, tls.getValue());
            if (tls.getValue()) save(accounts, values, onAdded);
            else confirmPlaintext(accounts, values, onAdded);
        } catch (IOException | RuntimeException exception) {
            status.setText("Не удалось сохранить: " + Workbench.message(exception));
        }
    }

    private void save(AccountStore accounts, Properties values, Consumer<String> onAdded) {
        try {
            String saved = accounts.save(values);
            close();
            onAdded.accept(saved);
        } catch (IOException | RuntimeException exception) {
            status.setText("Не удалось сохранить: " + Workbench.message(exception));
        }
    }

    /** Asks before saving an account without TLS; «Отмена» keeps the dialog open. */
    private void confirmPlaintext(
            AccountStore accounts, Properties values, Consumer<String> onAdded) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Сохранить без TLS?");
        dialog.setText(LoginScreen.plaintextWarning(values.getProperty("server.host", "")));
        dialog.setConfirmText("Сохранить без TLS");
        dialog.setConfirmButtonTheme("error primary");
        dialog.setCancelable(true);
        dialog.setCancelText("Отмена");
        dialog.addConfirmListener(event -> save(accounts, values, onAdded));
        dialog.open();
        Ui.focusCancel(dialog);
    }

    /** TLS of {@code base} for its own server, otherwise off. */
    private boolean defaultTls(Properties base) {
        return AccountStore.sameHost(base, host.getValue()) && AccountStore.tls(base);
    }
}
