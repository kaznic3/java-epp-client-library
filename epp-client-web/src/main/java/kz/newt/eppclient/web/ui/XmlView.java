package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.data.value.ValueChangeMode;
import kz.newt.eppclient.EppClient;

/**
 * Right panel: the exact request XML with its own OK button, above the exchange history. While the
 * text equals the form's XML, OK sends the form request; an edited text goes out as is.
 */
final class XmlView extends Div {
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
        addClassNames("tg-panel", "tg-chat");
        Div avatar = new Div(VaadinIcon.SERVER.create());
        avatar.addClassNames("tg-avatar", "small", "c-host");
        Span title = new Span("XML view");
        title.addClassName("tg-title");
        subtitle.addClassNames("tg-subtitle", "online");
        Div titles = new Div(title, subtitle);
        titles.addClassName("tg-titles");
        Div head = new Div(avatar, titles);
        head.addClassName("tg-chat-head");

        editor.setPlaceholder("XML запроса или свой <epp>…</epp>");
        editor.setHeight("210px");
        // The server must see the latest edit before either OK button can send this XML.
        editor.setValueChangeMode(ValueChangeMode.EAGER);
        editor.setMaxLength(EppClient.MAX_REQUEST_XML_BYTES);
        editor.addValueChangeListener(event -> refresh());
        editor.getElement().setAttribute("spellcheck", "false");
        note.addClassName("tg-note");
        send.addClassName("tg-send");
        send.setIcon(VaadinIcon.PAPERPLANE.create());
        send.getElement().setAttribute("aria-label", "Отправить XML");
        send.addClickListener(event -> onSend.run());
        Div row = new Div(note, send);
        row.addClassName("tg-composer-row");
        Div composer = new Div(editor, row);
        composer.addClassName("tg-composer");
        add(head, composer, log);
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
        note.removeClassName("edited");
        note.addClassName("error");
    }

    private void refresh() {
        String value = editor.getValue();
        boolean edited = !value.equals(baseline);
        note.removeClassNames("edited", "error");
        if (!xmlCommand) {
            note.setText("Просмотр запроса. Отправка — кнопкой формы.");
        } else if (edited && !value.isBlank()) {
            note.setText("Изменено вручную: OK отправит этот XML как есть.");
            note.addClassName("edited");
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
