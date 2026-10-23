package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.card.CardVariant;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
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
    private static final int MAX_MESSAGES = 80;
    private static final long MAX_HISTORY_CHARACTERS = 4L * 1024 * 1024;

    private record Entry(Component component, int characters) {}

    private final Span empty = new Span();
    private final Deque<Entry> entries = new ArrayDeque<>();
    private Card pending;
    private Span lastRequestMeta;
    private Details openResponse;
    private Card openResponseCard;
    private long historyCharacters;
    private boolean dated;
    private boolean trimmed;

    ExchangeLog() {
        setWidthFull();
        setPadding(true);
        getElement().setAttribute("role", "log");
        getElement().setAttribute("aria-label", "Журнал обмена с сервером");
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
        append(bubble, xml == null ? 0 : xml.length(), true);
    }

    void waiting(String text) {
        dropPending();
        VerticalLayout bubble = bubble();
        bubble.add(new Badge("Ожидание"), new Span(text));
        pending = append(bubble, text.length(), false);
    }

    /**
     * Incoming bubble. {@code code} is shown as a chip: 1xxx success, 2xxx failure; a blank code
     * hides the chip. Returns the bubble so callers can attach extra content such as a download.
     */
    VerticalLayout reply(String title, String code, String summary, String raw, String rawLabel) {
        dropPending();
        delivered();
        VerticalLayout bubble = bubble();
        if (code != null && !code.isBlank()) bubble.add(code(code));
        bubble.add(title(title));
        if (summary != null && !summary.isBlank()) bubble.add(text(summary));
        if (raw != null && !raw.isBlank()) bubble.add(latestResponse(rawLabel, raw));
        bubble.add(meta(now()));
        Card card =
                append(
                        bubble,
                        (summary == null ? 0 : summary.length()) + (raw == null ? 0 : raw.length()),
                        false);
        if (raw != null && !raw.isBlank()) openResponseCard = card;
        return bubble;
    }

    void failure(String message, String raw) {
        dropPending();
        VerticalLayout bubble = bubble();
        Badge status = new Badge("Ошибка", VaadinIcon.CLOSE.create());
        status.addThemeVariants(BadgeVariant.ERROR);
        bubble.add(status, title("Запрос не выполнен"), text(message));
        if (raw != null && !raw.isBlank()) bubble.add(latestResponse("XML ответа", raw));
        bubble.add(meta(now()));
        Card card = append(bubble, message.length() + (raw == null ? 0 : raw.length()), false);
        if (raw != null && !raw.isBlank()) openResponseCard = card;
    }

    void clear() {
        removeAll();
        pending = null;
        lastRequestMeta = null;
        openResponse = null;
        openResponseCard = null;
        entries.clear();
        historyCharacters = 0;
        dated = false;
        trimmed = false;
        add(empty);
    }

    private Card append(VerticalLayout bubble, int characters, boolean outgoing) {
        if (empty.getParent().isPresent()) remove(empty);
        if (!dated) {
            Span chip = new Span("Сегодня");
            add(chip);
            setAlignSelf(Alignment.CENTER, chip);
            dated = true;
        }

        Card card = new Card();
        card.addThemeVariants(outgoing ? CardVariant.OUTLINED : CardVariant.ELEVATED);
        card.setWidthFull();
        card.setMaxWidth("48rem");
        card.add(bubble);
        add(card);
        setAlignSelf(outgoing ? Alignment.END : Alignment.START, card);
        entries.addLast(new Entry(card, characters));
        historyCharacters += characters;
        trimHistory();
        card.getElement().executeJs("this.scrollIntoView({block: 'nearest'});");
        return card;
    }

    /** Keep the current exchange in full while older, possibly very large XML is released. */
    private void trimHistory() {
        while (entries.size() > 3
                && (entries.size() > MAX_MESSAGES || historyCharacters > MAX_HISTORY_CHARACTERS)) {
            Entry oldest = entries.removeFirst();
            historyCharacters -= oldest.characters();
            if (oldest.component() == openResponseCard) {
                openResponse = null;
                openResponseCard = null;
            }
            if (oldest.component().getParent().orElse(null) == this) remove(oldest.component());
            if (oldest.component() == pending) pending = null;
            if (!trimmed) {
                Span notice = new Span("Старые обмены скрыты для экономии памяти");
                addComponentAtIndex(1, notice);
                setAlignSelf(Alignment.CENTER, notice);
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
        bubble.setPadding(false);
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

    /** EPP 1xxx codes and HTTP 2xx are successful; failures keep their code visible. */
    private static Badge code(String value) {
        boolean success =
                value.matches("1\\d{3}")
                        || "greeting".equals(value)
                        || "doc".equals(value)
                        || httpStatus(value, 200, 299);
        boolean failure = value.matches("2\\d{3}") || httpStatus(value, 400, 599);
        Badge badge;
        if (success) {
            String label =
                    "greeting".equals(value) || "doc".equals(value) ? "Успех" : "Успех · " + value;
            badge = new Badge(label, VaadinIcon.CHECK.create());
            badge.addThemeVariants(BadgeVariant.SUCCESS);
        } else if (failure) {
            badge = new Badge("Ошибка · " + value, VaadinIcon.CLOSE.create());
            badge.addThemeVariants(BadgeVariant.ERROR);
        } else {
            badge = new Badge("Код: " + value);
        }
        return badge;
    }

    private static boolean httpStatus(String value, int first, int last) {
        if (!value.startsWith("HTTP ")) return false;
        try {
            int status = Integer.parseInt(value.substring(5).trim());
            return status >= first && status <= last;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    /** Raw XML stays available on demand without taking over the journal. */
    private Details latestResponse(String label, String content) {
        if (openResponse != null) openResponse.setOpened(false);
        openResponse = details(label, content);
        openResponseCard = null;
        openResponse.setOpened(false);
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
