package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import kz.newt.eppclient.web.session.PublicLookupService;
import kz.newt.rdap.DomainLookupResult;

/** Public domain search shown before EPP login and inside the connected application. */
final class PublicLookupPanel extends VerticalLayout {
    private final PublicLookupService lookups;
    private final TextField name = new TextField("Домен .KZ или .ҚАЗ");
    private final Button search = new Button("Найти");
    private final Span status = new Span();
    private final ProgressBar progress = new ProgressBar();
    private final TextArea result = new TextArea("Публичные данные");
    private long revision;

    PublicLookupPanel(PublicLookupService lookups, Runnable back) {
        this.lookups = lookups;
        setWidthFull();
        setMaxWidth("72rem");
        getStyle().set("margin-inline", "auto");
        name.setPlaceholder("Имя домена");
        name.setWidthFull();
        name.addKeyPressListener(com.vaadin.flow.component.Key.ENTER, event -> search());
        search.addThemeVariants(ButtonVariant.PRIMARY);
        search.addClickListener(event -> search());
        Button returnButton = new Button("Вернуться", event -> back.run());
        HorizontalLayout row = new HorizontalLayout(name, search);
        row.setWidthFull();
        row.setAlignItems(Alignment.BASELINE);
        row.expand(name);
        status.getElement().setAttribute("role", "status");
        status.getElement().setAttribute("aria-live", "polite");
        progress.setIndeterminate(true);
        progress.setVisible(false);
        result.setReadOnly(true);
        result.setWidthFull();
        result.setMinHeight("24rem");
        result.setVisible(false);

        add(new H2("Поиск домена"), row, progress, status, result, returnButton);
    }

    private void search() {
        UI ui = UI.getCurrent();
        if (ui == null || !search.isEnabled()) return;
        long expected = ++revision;
        search.setEnabled(false);
        progress.setVisible(true);
        result.setVisible(false);
        status.setText("Получение публичных данных…");
        lookups.lookup(name.getValue())
                .whenComplete(
                        (answer, error) -> {
                            if (!ui.isAttached()) return;
                            ui.access(
                                    () -> {
                                        if (expected != revision) return;
                                        search.setEnabled(true);
                                        progress.setVisible(false);
                                        if (error != null) {
                                            status.setText(
                                                    "Поиск временно недоступен. Повторите позже.");
                                            return;
                                        }
                                        showResult(answer);
                                    });
                        });
    }

    void showResult(DomainLookupResult answer) {
        status.setText(
                switch (answer.status()) {
                    case FOUND -> "Публичная запись найдена.";
                    case NOT_FOUND ->
                            "Публичная запись не найдена. Доступность регистрации не проверялась.";
                    case RATE_LIMITED -> "Источник ограничил запросы. Повторите позже.";
                    case UNAVAILABLE -> "Источник публичных данных временно недоступен.";
                    case INVALID_RESPONSE -> "Источник вернул некорректный ответ.";
                    case INVALID_QUERY ->
                            "Укажите одно доменное имя в зоне .KZ или .ҚАЗ, без URL и шаблонов.";
                });
        StringBuilder text = new StringBuilder();
        if (answer.domain() != null) {
            var d = answer.domain();
            text.append("Домен: ")
                    .append(d.unicodeName())
                    .append("\nASCII: ")
                    .append(d.asciiName());
            if (!d.registrarName().isBlank())
                text.append("\nРегистратор: ").append(d.registrarName());
            if (!d.registrarId().isBlank())
                text.append("\nID регистратора: ").append(d.registrarId());
            for (String value : d.statuses()) text.append("\nСтатус: ").append(value);
            for (var event : d.events())
                text.append("\n").append(event.action()).append(": ").append(event.date());
            for (String ns : d.nameservers()) text.append("\nNS: ").append(ns);
            if (d.delegationSigned() != null)
                text.append("\nDNSSEC: ").append(d.delegationSigned() ? "подписан" : "не подписан");
            for (var ds : d.dsData())
                text.append("\nDS: ")
                        .append(ds.keyTag())
                        .append(" ")
                        .append(ds.algorithm())
                        .append(" ")
                        .append(ds.digestType())
                        .append(" ")
                        .append(ds.digest());
        }
        text.append("\nИсточник: ")
                .append(answer.source())
                .append("\nПолучено: ")
                .append(answer.fetchedAt());
        result.setValue(text.toString().stripLeading());
        result.setVisible(true);
    }
}
