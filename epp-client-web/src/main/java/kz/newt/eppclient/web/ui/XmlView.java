package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.data.value.ValueChangeMode;
import kz.newt.eppclient.EppClient;

/**
 * Right panel: the exact request XML with its own OK button, above the exchange history. While the
 * text equals the form's XML, OK sends the form request; an edited text goes out as is.
 */
final class XmlView extends VerticalLayout {
    private final Span subtitle = new Span();
    private final TextArea editor = new TextArea();
    private final Span note = new Span();
    private final Button send = new Button("OK");
    private final ExchangeLog log = new ExchangeLog();

    private String baseline = "";
    private boolean baselineSent;
    private boolean xmlCommand = true;
    private boolean busy;
    private boolean formReady;

    XmlView(Runnable onSend) {
        setSizeFull();
        setMinWidth("20rem");
        H3 title = new H3("XML запроса и ответ сервера");

        editor.setPlaceholder("XML запроса или свой <epp>…</epp>");
        editor.setLabel("Запрос");
        editor.setWidthFull();
        editor.setHeight("16rem");
        // The server must see the latest edit before either OK button can send this XML.
        editor.setValueChangeMode(ValueChangeMode.EAGER);
        editor.setMaxLength(EppClient.MAX_REQUEST_XML_BYTES);
        editor.addValueChangeListener(event -> refresh());
        editor.getElement().setAttribute("spellcheck", "false");
        note.getElement().setAttribute("aria-live", "polite");
        send.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        send.setIcon(VaadinIcon.PAPERPLANE.create());
        send.getElement().setAttribute("aria-label", "Отправить XML");
        send.addClickListener(event -> onSend.run());
        HorizontalLayout row = new HorizontalLayout(note, send);
        row.setWidthFull();
        row.setAlignItems(Alignment.CENTER);
        row.expand(note);
        Scroller history = new Scroller(log);
        history.setSizeFull();
        add(title, subtitle, editor, row, history);
        expand(history);
    }

    ExchangeLog log() {
        return log;
    }

    void setHost(String text) {
        subtitle.setText(text);
    }

    /** Programmatic content; the baseline tells form XML apart from a manual edit. */
    void setRequest(String xml, boolean sent) {
        baseline = xml;
        baselineSent = sent;
        editor.setValue(xml);
        refresh();
    }

    String text() {
        return editor.getValue();
    }

    boolean unchanged() {
        return editor.getValue().equals(baseline);
    }

    boolean sent() {
        return baselineSent;
    }

    /** Non-XML commands (local tools, redacted login) only display their request. */
    void setXmlCommand(boolean value) {
        xmlCommand = value;
        editor.setReadOnly(!value);
        send.setVisible(value);
        refresh();
    }

    void setState(boolean busy, boolean formReady) {
        this.busy = busy;
        this.formReady = formReady;
        refresh();
    }

    void error(String message) {
        note.setText(message);
        note.getElement().setAttribute("role", "alert");
    }

    private void refresh() {
        String value = editor.getValue();
        boolean edited = !value.equals(baseline);
        note.getElement().removeAttribute("role");
        if (!xmlCommand) {
            note.setText("Просмотр запроса. Отправка — кнопкой формы.");
        } else if (edited && !value.isBlank()) {
            note.setText("Изменено вручную: OK отправит этот XML как есть.");
        } else if (baselineSent) {
            note.setText("Отправлено. Для нового запроса измените форму или XML.");
        } else if (!value.isBlank()) {
            note.setText("XML формы. OK здесь и в форме отправляет одно и то же.");
        } else {
            note.setText("Заполните форму или вставьте свой XML.");
        }
        send.setEnabled(
                !busy
                        && xmlCommand
                        && !value.isBlank()
                        && (edited || (!baselineSent && formReady)));
    }
}
