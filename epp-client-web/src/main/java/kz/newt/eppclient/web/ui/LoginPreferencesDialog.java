package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.TextField;
import java.io.IOException;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.LoginFiles;

/** Turns auto-login for the remembered account and profile on or off during a session. */
final class LoginPreferencesDialog extends Dialog {
    LoginPreferencesDialog(EppConnectionService connections, Runnable onSaved) {
        setHeaderTitle("Настройки входа");
        setWidth("min(34rem, 92vw)");
        setDraggable(true);
        Button close = new Button(VaadinIcon.CLOSE.create(), event -> close());
        close.addThemeVariants(ButtonVariant.TERTIARY);
        close.setAriaLabel("Закрыть окно");
        getHeader().add(close);
        LoginFiles files = connections.loginFiles();
        Checkbox auto = new Checkbox("Входить автоматически при запуске");
        Span status = new Span();
        status.getElement().setAttribute("aria-live", "polite");
        LoginFiles.Preferences saved = read(files, status);
        boolean complete = saved.account() != null && saved.profile() != null;
        FormLayout content = Ui.form();
        content.add(
                Ui.secondary(
                        new Span(
                                complete
                                        ? "Последний вход из файла аккаунта. Изменение применится"
                                                + " при следующем запуске."
                                        : "Последний вход не был выполнен из файла аккаунта,"
                                                + " автовход недоступен.")),
                2);
        if (complete) {
            content.add(
                    readOnly("Аккаунт", files.relative(saved.account())),
                    readOnly("Профиль", files.relative(saved.profile())));
        }
        auto.setValue(saved.autoLogin());
        auto.setEnabled(complete);
        content.add(auto, 2);
        content.add(Ui.alert(status, true), 2);
        add(content);
        Button save =
                new Button(
                        "Сохранить",
                        event -> {
                            try {
                                files.savePreferences(
                                        saved.account(), saved.profile(), auto.getValue());
                                onSaved.run();
                                close();
                            } catch (IOException | RuntimeException exception) {
                                status.setText(
                                        "Не удалось сохранить: " + Workbench.message(exception));
                            }
                        });
        save.addThemeVariants(ButtonVariant.PRIMARY);
        Button cancel = new Button("Отмена", event -> close());
        cancel.addThemeVariants(ButtonVariant.TERTIARY);
        getFooter().add(cancel, save);
    }

    private static TextField readOnly(String label, String value) {
        TextField field = new TextField(label);
        field.setValue(value);
        field.setReadOnly(true);
        return field;
    }

    private static LoginFiles.Preferences read(LoginFiles files, Span status) {
        try {
            return files.preferences();
        } catch (IOException | RuntimeException exception) {
            status.setText("Настройки не прочитаны: " + Workbench.message(exception));
            return new LoginFiles.Preferences(null, null, false);
        }
    }
}
