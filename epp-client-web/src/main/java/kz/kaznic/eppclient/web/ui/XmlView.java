package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.AttachmentType;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import java.util.function.Consumer;
import kz.kaznic.eppclient.EppClient;
import org.xml.sax.SAXParseException;

/**
 * XML request editor below the command form. An unchanged preview submits the original prepared
 * request; manually edited XML is submitted as displayed. The exchange journal is exposed through
 * {@link #journal()} for placement in a separate column.
 */
final class XmlView extends VerticalLayout {
    private final XmlCodeEditor editor = new XmlCodeEditor("");
    private final Span note = Ui.secondary(new Span());
    private final Button send = new Button("Отправить XML");
    private final Button toggleXml = new Button("Скрыть XML", VaadinIcon.ANGLE_DOWN.create());
    private final Button formatXml = new Button("Форматировать", VaadinIcon.INDENT.create());
    private final ExchangeLog log;
    private final HorizontalLayout row = new HorizontalLayout(note, send);
    private final VerticalLayout xmlPanel = new VerticalLayout();
    private final VerticalLayout journal = new VerticalLayout();
    private Consumer<Boolean> onExpandedChange = expanded -> {};

    private String baseline = "";
    private boolean baselineSent;
    private boolean xmlCommand = true;
    private boolean busy;
    private boolean formReady;
    private boolean xmlExpanded = true;

    /** Journal parameters are shown but not offered for reuse, e.g. in offline checks. */
    XmlView(Runnable onSend) {
        this(onSend, null);
    }

    XmlView(Runnable onSend, Consumer<ExchangeLog.Parameter> onReuse) {
        this(onSend, onReuse, null);
    }

    XmlView(Runnable onSend, Consumer<ExchangeLog.Parameter> onReuse, Runnable onHistory) {
        this.log = new ExchangeLog(onReuse);
        setSizeFull();
        setMinHeight("0");
        setPadding(false);
        setSpacing(false);

        toggleXml.addThemeVariants(ButtonVariant.TERTIARY);
        toggleXml.getElement().setAttribute("aria-expanded", "true");
        toggleXml.addClickListener(event -> setXmlExpanded(!xmlExpanded));
        formatXml.addThemeVariants(ButtonVariant.TERTIARY);
        formatXml.setTooltipText("Отступы в 4 пробела · Ctrl+Shift+F");
        formatXml.addClickListener(event -> formatRequest());
        editor.onFormat(this::formatRequest);
        editor.setAccessibleName("Текст запроса");
        H4 heading = new H4("XML-запрос");
        heading.addClassName("epp-pane-title");
        HorizontalLayout header = new HorizontalLayout(heading, formatXml, toggleXml);
        header.addClassName("epp-pane-header");
        header.setWidthFull();
        header.setPadding(true);
        header.setWrap(true);
        header.setAlignItems(Alignment.CENTER);
        header.expand(heading);

        editor.setHeightFull();
        editor.setMaxLength(EppClient.MAX_REQUEST_XML_BYTES);
        editor.addValueChangeListener(event -> refresh());
        note.getElement().setAttribute("aria-live", "polite");
        // Not primary: the form's «Отправить запрос» is the one main action of the screen.
        send.setIcon(VaadinIcon.PAPERPLANE.create());
        send.getElement().setAttribute("aria-label", "Отправить XML");
        send.addClickListener(event -> onSend.run());
        row.setWidthFull();
        row.setAlignItems(Alignment.CENTER);
        row.expand(note);
        xmlPanel.setWidthFull();
        xmlPanel.setMinHeight("8rem");
        xmlPanel.setPadding(true);
        xmlPanel.getStyle().set("padding-top", "0");
        xmlPanel.add(editor, row);
        xmlPanel.expand(editor);
        add(header, xmlPanel);
        expand(xmlPanel);

        Scroller history = Ui.scroller(log);
        history.setSizeFull();
        history.setMinHeight("0");
        // Icon only: with a text label the header wrapped onto a second row in a 1440 px window.
        Button clear = new Button(VaadinIcon.TRASH.create(), event -> log.clear());
        clear.addThemeVariants(ButtonVariant.TERTIARY);
        clear.setTooltipText("Очистить журнал текущей страницы");
        clear.setAriaLabel("Очистить журнал");
        Button savedHistory = new Button("История", VaadinIcon.CLOCK.create());
        savedHistory.addThemeVariants(ButtonVariant.TERTIARY);
        savedHistory.setTooltipText("История операций для текущего сервера и учётной записи");
        savedHistory.setEnabled(onHistory != null);
        savedHistory.addClickListener(
                event -> {
                    if (onHistory != null) onHistory.run();
                });
        H4 historyTitle = new H4("Журнал обмена");
        historyTitle.addClassName("epp-pane-title");
        HorizontalLayout historyHeader =
                new HorizontalLayout(
                        historyTitle, log.count(), savedHistory, exportJournal(log), clear);
        historyHeader.addClassName("journal-header");
        historyHeader.addClassName("epp-pane-header");
        historyHeader.setWidthFull();
        historyHeader.setPadding(true);
        historyHeader.setAlignItems(Alignment.CENTER);
        historyHeader.expand(historyTitle);
        journal.setSizeFull();
        journal.setMinHeight("0");
        journal.setMinWidth("20rem");
        journal.setPadding(false);
        journal.setSpacing(false);
        journal.add(historyHeader, log.filters(), history);
        journal.expand(history);
    }

    /** Icon button that downloads the journal as a ZIP with one file per exchange. */
    static Anchor exportJournal(ExchangeLog log) {
        Button button = new Button(VaadinIcon.DOWNLOAD.create());
        button.addThemeVariants(ButtonVariant.TERTIARY);
        button.setTooltipText("Выгрузить журнал в ZIP: XML запросов и ответов, секреты скрыты");
        button.setAriaLabel("Выгрузить журнал");
        Anchor download = new Anchor(log.exportHandler(), AttachmentType.DOWNLOAD, "");
        download.add(button);
        return download;
    }

    /** The exchange history with its own scroll; the workbench shows it as the right column. */
    Component journal() {
        return journal;
    }

    /** Notifies the form layout when the XML panel changes visibility. */
    void onExpandedChange(Consumer<Boolean> listener) {
        onExpandedChange = listener;
    }

    boolean xmlExpanded() {
        return xmlExpanded;
    }

    private void setXmlExpanded(boolean expanded) {
        if (xmlExpanded == expanded) return;
        xmlExpanded = expanded;
        xmlPanel.setVisible(expanded);
        // Collapsed, only the header stays under the form and takes its natural height.
        if (expanded) {
            setHeightFull();
            setMinHeight("0");
        } else {
            setHeight(null);
            setMinHeight(null);
        }
        toggleXml.setText(expanded ? "Скрыть XML" : "Показать XML");
        toggleXml.setIcon((expanded ? VaadinIcon.ANGLE_DOWN : VaadinIcon.ANGLE_UP).create());
        toggleXml.getElement().setAttribute("aria-expanded", String.valueOf(expanded));
        formatXml.setVisible(expanded && xmlCommand);
        onExpandedChange.accept(expanded);
    }

    ExchangeLog log() {
        return log;
    }

    /** Sets programmatic content and records the baseline used to detect manual XML edits. */
    void setRequest(String xml, boolean sent) {
        baseline = XmlFormatting.forDisplay(xml);
        baselineSent = sent;
        editor.setValue(baseline);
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
        Ui.alert(note, true);
    }

    private void formatRequest() {
        if (busy || !xmlCommand || editor.getValue().isBlank()) return;
        String value = editor.getValue();
        try {
            if (value.length() > EppClient.MAX_REQUEST_XML_BYTES)
                throw new IllegalArgumentException(
                        "Размер XML-запроса превышает допустимый предел");
            String formatted = XmlFormatting.format(value);
            if (formatted.length() > EppClient.MAX_REQUEST_XML_BYTES)
                throw new IllegalArgumentException("XML с отступами превышает допустимый размер");
            // Formatting alone must not turn a prepared form request into a manual command.
            if (unchanged()) baseline = formatted;
            editor.setValue(formatted);
            refresh();
        } catch (IllegalArgumentException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof SAXParseException parse) {
                error(
                        "XML не отформатирован: ошибка в строке "
                                + parse.getLineNumber()
                                + ", столбце "
                                + parse.getColumnNumber()
                                + ". "
                                + parse.getMessage());
            } else {
                error("XML не отформатирован: " + exception.getMessage());
            }
        }
    }

    private void refresh() {
        String value = editor.getValue();
        boolean edited = !value.equals(baseline);
        formatXml.setEnabled(!busy && !value.isBlank());
        formatXml.setVisible(xmlExpanded && xmlCommand);
        note.getElement().removeAttribute("role");
        Ui.alert(note, false);
        if (!xmlCommand) {
            note.setText("Предварительный просмотр запроса. Отправка выполняется из формы.");
        } else if (edited && !value.isBlank()) {
            note.setText("XML изменён вручную. При отправке используется содержимое редактора.");
        } else if (baselineSent) {
            note.setText(
                    "Запрос отправлен. Новый запрос формируется после изменения формы или XML.");
        } else if (!value.isBlank()) {
            note.setText("XML формы. Tab — отступ; Esc, затем Tab — выйти из редактора.");
        } else {
            note.setText("Запрос формируется из данных формы или XML в редакторе.");
        }
        send.setEnabled(
                !busy
                        && xmlCommand
                        && !value.isBlank()
                        && (edited || (!baselineSent && formReady)));
    }
}
