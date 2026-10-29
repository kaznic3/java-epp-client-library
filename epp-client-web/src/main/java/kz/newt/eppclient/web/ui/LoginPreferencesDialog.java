package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import java.io.IOException;
import kz.newt.eppclient.web.session.EppConnectionService;
import kz.newt.eppclient.web.session.LoginFiles;

/** Turns auto-login for the remembered account and profile on or off during a session. */
final class LoginPreferencesDialog extends Dialog {
    LoginPreferencesDialog(EppConnectionService connections, Runnable onSaved) {
        setHeaderTitle("Настройки входа");
        setWidth("34rem");
        LoginFiles files = connections.loginFiles();
        Checkbox auto = new Checkbox("Входить автоматически при запуске");
        Span remembered = new Span();
        Span status = new Span();
        status.getElement().setAttribute("aria-live", "polite");
        LoginFiles.Preferences saved = read(files, status);
        boolean complete = saved.account() != null && saved.profile() != null;
        remembered.setText(
                complete
                        ? "Последний вход: "
                                + files.relative(saved.account())
                                + " с профилем "
                                + files.relative(saved.profile())
                        : "Последний вход не был выполнен из файла аккаунта, автовход недоступен.");
        auto.setValue(saved.autoLogin());
        auto.setEnabled(complete);
        add(
                new VerticalLayout(
                        new Span("Изменение применится при следующем запуске."),
                        remembered,
                        auto,
                        status));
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
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        getFooter().add(new Button("Отмена", event -> close()), save);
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
