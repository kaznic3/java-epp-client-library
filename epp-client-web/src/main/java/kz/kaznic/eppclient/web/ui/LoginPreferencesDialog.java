package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import java.io.IOException;
import java.math.BigDecimal;
import kz.kaznic.eppclient.web.session.AccountStore;
import kz.kaznic.eppclient.web.session.EppConnectionService;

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
        AccountStore files = connections.accounts();
        Checkbox auto = new Checkbox("Входить автоматически при запуске");
        auto.getElement().setAttribute("data-required", "false");
        Span status = new Span();
        status.getElement().setAttribute("aria-live", "polite");
        AccountStore.Preferences saved = read(files, status);
        boolean complete = saved.account() != null;
        FormLayout content = Ui.form();
        content.add(
                Ui.secondary(
                        new Span(
                                complete
                                        ? "Настройка применяется при следующем запуске приложения."
                                        : "Автоматический вход требует сохранённой учётной записи.")),
                2);
        if (complete) {
            content.add(readOnly("Учётная запись", saved.account()), 2);
        }
        auto.setValue(saved.autoLogin());
        auto.setEnabled(complete);
        content.add(auto, 2);
        String account =
                connections.activeAccount() != null ? connections.activeAccount() : saved.account();
        Checkbox polling = new Checkbox("Автоматически получать и подтверждать сообщения реестра");
        IntegerField minutes = new IntegerField("Интервал, минут");
        minutes.setMin(AccountStore.SessionSettings.MIN_POLL_MINUTES);
        minutes.setMax(AccountStore.SessionSettings.MAX_POLL_MINUTES);
        TextField threshold = new TextField("Предупреждать при балансе ниже");
        threshold.setHelperText(
                "Пустое поле — предупреждение выключено. Значения в единицах ответа реестра.");
        AccountStore.SessionSettings session = AccountStore.SessionSettings.OFF;
        if (account != null) {
            try {
                session = files.sessionSettings(account);
            } catch (IOException | RuntimeException exception) {
                status.setText("Настройки сеанса не прочитаны: " + Workbench.message(exception));
            }
        }
        polling.setValue(session.polling());
        polling.setEnabled(account != null);
        minutes.setValue(
                session.polling()
                        ? session.pollMinutes()
                        : AccountStore.SessionSettings.DEFAULT_POLL_MINUTES);
        minutes.setEnabled(account != null && polling.getValue());
        polling.addValueChangeListener(e -> minutes.setEnabled(account != null && e.getValue()));
        threshold.setEnabled(account != null);
        threshold.setValue(
                session.balanceThreshold() == null
                        ? ""
                        : session.balanceThreshold().toPlainString());
        content.add(
                new Span("Сеанс учётной записи: " + (account == null ? "не выбрана" : account)), 2);
        content.add(polling, 2);
        content.add(minutes, 2);
        content.add(threshold, 2);
        content.add(
                Ui.secondary(
                        new Span(
                                "Сообщения сначала сохраняются в SQLite, затем подтверждаются (ack). Настройки сеанса применяются сразу.")),
                2);
        content.add(Ui.alert(status, true), 2);
        add(content);
        Button save =
                new Button(
                        "Сохранить",
                        event -> {
                            try {
                                if (account != null) {
                                    if (polling.getValue() && minutes.getValue() == null)
                                        throw new IllegalArgumentException("Укажите интервал poll");
                                    BigDecimal limit =
                                            threshold.getValue().isBlank()
                                                    ? null
                                                    : new BigDecimal(threshold.getValue().trim());
                                    files.saveSessionSettings(
                                            account,
                                            new AccountStore.SessionSettings(
                                                    polling.getValue() ? minutes.getValue() : 0,
                                                    limit));
                                    connections.reloadSessionSettings();
                                }
                                files.savePreferences(saved.account(), auto.getValue());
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

    private static AccountStore.Preferences read(AccountStore files, Span status) {
        try {
            return files.preferences();
        } catch (IOException | RuntimeException exception) {
            status.setText("Настройки не прочитаны: " + Workbench.message(exception));
            return new AccountStore.Preferences(null, false);
        }
    }
}
