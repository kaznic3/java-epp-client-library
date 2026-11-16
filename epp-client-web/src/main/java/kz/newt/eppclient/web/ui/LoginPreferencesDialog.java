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

/** Configures automatic login for the saved server profile. */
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
        auto.getElement().setAttribute("data-required", "false");
        Span status = new Span();
        status.getElement().setAttribute("aria-live", "polite");
        LoginFiles.Preferences saved = read(files, status);
        boolean complete = saved.profile() != null;
        FormLayout content = Ui.form();
        content.add(
                Ui.secondary(
                        new Span(
                                complete
                                        ? "Настройка применяется при следующем запуске приложения."
                                        : "Автоматический вход требует профиля, сохранённого в форме подключения.")),
                2);
        if (complete) {
            content.add(readOnly("Профиль", files.relative(saved.profile())), 2);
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
                                files.savePreferences(saved.profile(), auto.getValue());
                                onSaved.run();
                                close();
                            } catch (IOException | RuntimeException exception) {
                                status.setText(
                                        "Не удалось сохранить настройки входа: "
                                                + Workbench.message(exception));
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
            return new LoginFiles.Preferences(null, false);
        }
    }
}
