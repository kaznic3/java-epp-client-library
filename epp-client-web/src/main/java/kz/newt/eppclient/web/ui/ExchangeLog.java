package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Bounded history of requests and replies. Content lives in page memory and is cleared on logout.
 */
final class ExchangeLog extends VerticalLayout {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String FAILED = "ошибка";
    private static final int MAX_MESSAGES = 80;
    private static final long MAX_HISTORY_CHARACTERS = 4L * 1024 * 1024;

    private record Entry(Component component, int characters) {}

    private final Span empty = new Span();
    private final Deque<Entry> entries = new ArrayDeque<>();
    private VerticalLayout pending;
    private Span lastRequestMeta;
    private Details openResponse;
    private long historyCharacters;
    private boolean dated;
    private boolean trimmed;

    ExchangeLog() {
        setWidthFull();
        setPadding(false);
        empty.setText(
                "Здесь появятся отправленные запросы и ответы сервера. "
                        + "XML хранится только на этой странице и очищается при выходе.");
        add(empty);
    }

    /** Outgoing bubble with the exact request; the meta gets a second tick on reply. */
    void request(String title, String xml, String detailsLabel) {
        VerticalLayout bubble = bubble();
        bubble.add(title(title));
        if (xml != null && !xml.isBlank()) bubble.add(details(detailsLabel, xml));
        lastRequestMeta = meta(now() + " ✓");
        bubble.add(lastRequestMeta);
        append(bubble, xml == null ? 0 : xml.length());
    }

    void waiting(String text) {
        dropPending();
        pending = bubble();
        pending.add(text(text));
        append(pending, text.length());
    }

    /**
     * Incoming bubble. {@code code} is shown as a chip: 1xxx success, 2xxx failure; a blank code
     * hides the chip. Returns the bubble so callers can attach extra content such as a download.
     */
    VerticalLayout reply(String title, String code, String summary, String raw, String rawLabel) {
        dropPending();
        delivered();
        VerticalLayout bubble = bubble();
        HorizontalLayout head = new HorizontalLayout();
        if (code != null && !code.isBlank()) head.add(code(code));
        head.add(new Span(title));
        bubble.add(head);
        if (summary != null && !summary.isBlank()) bubble.add(text(summary));
        if (raw != null && !raw.isBlank()) bubble.add(latestResponse(rawLabel, raw));
        bubble.add(meta(now()));
        append(bubble, (summary == null ? 0 : summary.length()) + (raw == null ? 0 : raw.length()));
        return bubble;
    }

    void failure(String message, String raw) {
        dropPending();
        VerticalLayout bubble = bubble();
        HorizontalLayout head = new HorizontalLayout();
        head.add(code(FAILED), new Span("Запрос не выполнен"));
        bubble.add(head, text(message));
        if (raw != null && !raw.isBlank()) bubble.add(latestResponse("XML ответа", raw));
        bubble.add(meta(now()));
        append(bubble, message.length() + (raw == null ? 0 : raw.length()));
    }

    void clear() {
        removeAll();
        pending = null;
        lastRequestMeta = null;
        openResponse = null;
        entries.clear();
        historyCharacters = 0;
        dated = false;
        trimmed = false;
        add(empty);
    }

    private void append(Component bubble, int characters) {
        if (empty.getParent().isPresent()) remove(empty);
        if (!dated) {
            Span chip = new Span("Сегодня");
            add(chip);
            dated = true;
        }
        add(bubble);
        entries.addLast(new Entry(bubble, characters));
        historyCharacters += characters;
        trimHistory();
        bubble.getElement().executeJs("this.scrollIntoView({block: 'nearest'});");
    }

    /** Keep the current exchange in full while older, possibly very large XML is released. */
    private void trimHistory() {
        while (entries.size() > 3
                && (entries.size() > MAX_MESSAGES || historyCharacters > MAX_HISTORY_CHARACTERS)) {
            Entry oldest = entries.removeFirst();
            historyCharacters -= oldest.characters();
            if (openResponse != null && openResponse.getParent().orElse(null) == oldest.component())
                openResponse = null;
            if (oldest.component().getParent().orElse(null) == this) remove(oldest.component());
            if (oldest.component() == pending) pending = null;
            if (!trimmed) {
                Span notice = new Span("Старые обмены скрыты для экономии памяти");
                addComponentAtIndex(1, notice);
                trimmed = true;
            }
        }
    }

    private void dropPending() {
        if (pending != null) {
            remove(pending);
            for (Iterator<Entry> iterator = entries.iterator(); iterator.hasNext(); ) {
                Entry entry = iterator.next();
                if (entry.component() == pending) {
                    historyCharacters -= entry.characters();
                    iterator.remove();
                    break;
                }
            }
            pending = null;
        }
    }

    private void delivered() {
        if (lastRequestMeta != null) {
            lastRequestMeta.setText(lastRequestMeta.getText().replace(" ✓", " ✓✓"));
            lastRequestMeta = null;
        }
    }

    private static VerticalLayout bubble() {
        VerticalLayout bubble = new VerticalLayout();
        bubble.setWidthFull();
        return bubble;
    }

    private static H4 title(String value) {
        return new H4(value);
    }

    private static TextArea text(String value) {
        TextArea text = new TextArea("Результат");
        text.setWidthFull();
        text.setMinHeight("5rem");
        text.setMaxHeight("18rem");
        text.setReadOnly(true);
        text.setValue(value);
        return text;
    }

    /** Keep the result code visible independently of the selected theme. */
    private static Span code(String value) {
        return new Span("Код: " + value);
    }

    /** The newest full response stays expanded under its summary; older ones fold away. */
    private Details latestResponse(String label, String content) {
        if (openResponse != null) openResponse.setOpened(false);
        openResponse = details(label, content);
        openResponse.setOpened(true);
        return openResponse;
    }

    private static Details details(String label, String content) {
        TextArea raw = new TextArea();
        raw.setWidthFull();
        raw.setMinHeight("12rem");
        raw.setMaxHeight("28rem");
        raw.setReadOnly(true);
        raw.setValue(content);
        raw.getElement().setAttribute("aria-label", label);
        raw.getElement().setAttribute("spellcheck", "false");
        Details details = new Details(label, raw);
        details.setWidthFull();
        return details;
    }

    private static Span meta(String value) {
        return new Span(value);
    }

    private static String now() {
        return LocalTime.now().format(TIME);
    }
}
