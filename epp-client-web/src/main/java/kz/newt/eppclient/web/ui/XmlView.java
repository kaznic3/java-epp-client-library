package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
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
    private final Button send = new Button("Отправить XML");
    private final Button toggleXml = new Button("Скрыть XML");
    private final ExchangeLog log = new ExchangeLog();
    private final HorizontalLayout row = new HorizontalLayout(note, send);
    private final Scroller history = new Scroller(log);
    private final VerticalLayout xmlPanel = new VerticalLayout();
    private final VerticalLayout historyPanel = new VerticalLayout();
    private final SplitLayout panes = new SplitLayout();

    private String baseline = "";
    private boolean baselineSent;
    private boolean xmlCommand = true;
    private boolean busy;
    private boolean formReady;
    private boolean xmlExpanded = true;

    XmlView(Runnable onSend) {
        setSizeFull();
        setMinHeight("0");
        setMinWidth("20rem");
        setPadding(false);
        setSpacing(false);

        Span heading = new Span("XML-запрос");
        toggleXml.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        toggleXml.getElement().setAttribute("aria-expanded", "true");
        toggleXml.addClickListener(event -> setXmlExpanded(!xmlExpanded));
        HorizontalLayout header = new HorizontalLayout(heading, toggleXml);
        header.setWidthFull();
        header.setPadding(true);
        header.setAlignItems(Alignment.CENTER);
        header.expand(heading);

        editor.setPlaceholder("XML запроса или свой <epp>…</epp>");
        editor.setLabel("Текст запроса");
        editor.setWidthFull();
        editor.setHeightFull();
        editor.setMinHeight("6rem");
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
        row.setWidthFull();
        row.setAlignItems(Alignment.CENTER);
        row.expand(note);
        xmlPanel.setSizeFull();
        xmlPanel.setMinHeight("11rem");
        xmlPanel.add(subtitle, editor, row);
        xmlPanel.expand(editor);

        HorizontalLayout historyHeader = new HorizontalLayout(new Span("Журнал обмена"));
        historyHeader.setWidthFull();
        historyHeader.setPadding(true);
        history.setSizeFull();
        history.setMinHeight("0");
        history.setScrollDirection(Scroller.ScrollDirection.VERTICAL);
        historyPanel.setSizeFull();
        historyPanel.setMinHeight("10rem");
        historyPanel.setPadding(false);
        historyPanel.setSpacing(false);
        historyPanel.add(historyHeader, history);
        historyPanel.expand(history);

        panes.setOrientation(SplitLayout.Orientation.VERTICAL);
        panes.addToPrimary(xmlPanel);
        panes.addToSecondary(historyPanel);
        panes.setSizeFull();
        panes.setMinHeight("0");
        panes.setSplitterPosition(40);
        add(header, panes);
        expand(panes);
    }

    private void setXmlExpanded(boolean expanded) {
        if (xmlExpanded == expanded) return;
        xmlExpanded = expanded;
        if (expanded) {
            remove(historyPanel);
            panes.addToSecondary(historyPanel);
            panes.setVisible(true);
            expand(panes);
        } else {
            panes.remove(historyPanel);
            panes.setVisible(false);
            add(historyPanel);
            expand(historyPanel);
        }
        toggleXml.setText(expanded ? "Скрыть XML" : "Показать XML");
        toggleXml.getElement().setAttribute("aria-expanded", String.valueOf(expanded));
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

    /** Requests that cannot be resent through the raw EPP command editor remain read-only. */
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
