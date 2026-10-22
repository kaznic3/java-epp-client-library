package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeDetails;
import com.vaadin.flow.component.html.Pre;
import com.vaadin.flow.component.html.Span;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Chat-like history of requests and replies on this page. It lives in page memory only and is
 * cleared on logout, like the rest of the XML.
 */
final class ExchangeLog extends Div {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String FAILED = "ошибка";
    private static final int MAX_MESSAGES = 80;
    private static final long MAX_HISTORY_CHARACTERS = 4L * 1024 * 1024;

    private record Entry(Component component, int characters) {}

    private final Div empty = new Div();
    private final Deque<Entry> entries = new ArrayDeque<>();
    private Div pending;
    private Span lastRequestMeta;
    private NativeDetails openResponse;
    private long historyCharacters;
    private boolean dated;
    private boolean trimmed;

    ExchangeLog() {
        addClassName("tg-log");
        empty.addClassName("tg-empty");
        empty.setText(
                "Здесь появятся отправленные запросы и ответы сервера. "
                        + "XML хранится только на этой странице и очищается при выходе.");
        add(empty);
    }

    /** Outgoing bubble with the exact request; the meta gets a second tick on reply. */
    void request(String title, String xml, String detailsLabel) {
        Div bubble = bubble("out");
        bubble.add(title(title));
        if (xml != null && !xml.isBlank()) bubble.add(details(detailsLabel, xml));
        lastRequestMeta = meta(now() + " ✓");
        bubble.add(lastRequestMeta);
        append(bubble, xml == null ? 0 : xml.length());
    }

    void waiting(String text) {
        dropPending();
        pending = bubble("in", "waiting");
        pending.add(text(text));
        append(pending, text.length());
    }

    /**
     * Incoming bubble. {@code code} is shown as a chip: 1xxx success, 2xxx failure; a blank code
     * hides the chip. Returns the bubble so callers can attach extra content such as a download.
     */
    Div reply(String title, String code, String summary, String raw, String rawLabel) {
        dropPending();
        delivered();
        Div bubble = bubble("in");
        Div head = new Div();
        head.addClassName("tg-bubble-title");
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
        Div bubble = bubble("in", "error");
        Div head = new Div();
        head.addClassName("tg-bubble-title");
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
            chip.addClassName("tg-chip");
            add(chip);
            dated = true;
        }
        add(bubble);
        entries.addLast(new Entry(bubble, characters));
        historyCharacters += characters;
        trimHistory();
        getElement()
                .executeJs("requestAnimationFrame(() => { this.scrollTop = this.scrollHeight; })");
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
                notice.addClassName("tg-chip");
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

    private static Div bubble(String... classes) {
        Div bubble = new Div();
        bubble.addClassName("tg-bubble");
        bubble.addClassNames(classes);
        return bubble;
    }

    private static Div title(String value) {
        Div title = new Div(new Span(value));
        title.addClassName("tg-bubble-title");
        return title;
    }

    private static Div text(String value) {
        Div text = new Div();
        text.addClassName("tg-bubble-text");
        text.setText(value);
        return text;
    }

    /** EPP 1xxx is success and 2xxx failure; any other label is a neutral note. */
    private static Span code(String value) {
        Span code = new Span(value);
        code.addClassName("tg-code");
        char first = value.isEmpty() ? ' ' : value.charAt(0);
        if (first == '2' || value.equals(FAILED)) code.addClassName("fail");
        else if (first != '1') code.addClassName("note");
        return code;
    }

    /** The newest full response stays expanded under its summary; older ones fold away. */
    private NativeDetails latestResponse(String label, String content) {
        if (openResponse != null) openResponse.setOpen(false);
        openResponse = details(label, content);
        openResponse.setOpen(true);
        return openResponse;
    }

    private static NativeDetails details(String label, String content) {
        return new NativeDetails(label, new Pre(content));
    }

    private static Span meta(String value) {
        Span meta = new Span(value);
        meta.addClassName("tg-bubble-meta");
        return meta;
    }

    private static String now() {
        return LocalTime.now().format(TIME);
    }
}
