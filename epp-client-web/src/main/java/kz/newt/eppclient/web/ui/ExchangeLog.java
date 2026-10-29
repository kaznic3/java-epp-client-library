package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.card.CardVariant;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.Notification.Position;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Bounded history of exchanges. One entry per exchange instead of request and reply bubbles: a
 * header with state badge and time, collapsed request and response XML, copyable parameters.
 * Content lives in page memory and is cleared on logout.
 */
final class ExchangeLog extends VerticalLayout {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int MAX_MESSAGES = 80;
    private static final long MAX_HISTORY_CHARACTERS = 4L * 1024 * 1024;

    private record Stored(Card card, int characters) {}

    /** A labeled value from an exchange that the user can put back into the form. */
    record Parameter(String label, String value) {}

    private final Span empty = new Span();
    private final Deque<Stored> entries = new ArrayDeque<>();
    private final Consumer<Parameter> onReuse;
    private Card pending;
    private Map<String, String> requestParameters;
    private Badge sendingBadge;
    private Component waitingNote;
    private Details openResponse;
    private long historyCharacters;
    private boolean trimmed;

    ExchangeLog(Consumer<Parameter> onReuse) {
        this.onReuse = onReuse;
        setWidthFull();
        setPadding(true);
        getElement().setAttribute("role", "log");
        getElement().setAttribute("aria-label", "Журнал обмена с сервером");
        empty.setText(
                "Здесь появятся отправленные запросы и ответы сервера. "
                        + "XML хранится только на этой странице и очищается при выходе.");
        add(empty);
    }

    /** Opens one journal entry with the request XML; {@link #reply} completes it. */
    void request(String title, String xml, String detailsLabel) {
        dropPending();
        requestParameters = null;
        Card card = entry(title);
        pending = card;
        sendingBadge = new Badge("Отправляется…");
        head(card).addComponentAsFirst(sendingBadge);
        addRequest(card, xml, detailsLabel);
    }

    /** Status note on the open entry, for example a multi-step document or RDAP wait. */
    void waiting(String text) {
        if (pending == null) {
            request("Обмен", "", "");
        }
        waitingNote = new Span(text);
        waitingNote.getElement().setAttribute("data-waiting", "");
        body(pending).add(waitingNote);
    }

    /**
     * Completes the open entry: success or failure badge by {@code code} (1xxx success, 2xxx
     * failure), the summary above the request, then the response and the parameters of both.
     * Returns the content so callers can attach extra blocks such as a download link at index 1.
     */
    VerticalLayout reply(String title, String code, String summary, String raw, String rawLabel) {
        return reply(title, code, summary, "", "", raw, rawLabel);
    }

    /**
     * Same as above for exchanges whose request is known only afterwards, such as the requests of a
     * multi-step document or an RDAP URL; it is shown unless the entry already has one.
     */
    VerticalLayout reply(
            String title,
            String code,
            String summary,
            String request,
            String requestLabel,
            String raw,
            String rawLabel) {
        Card card = complete(title, state(code));
        if (requestParameters == null) addRequest(card, request, requestLabel);
        finish(card, summary, raw, rawLabel);
        return body(card);
    }

    void failure(String message, String raw) {
        Badge error = new Badge("Ошибка", VaadinIcon.CLOSE.create());
        error.addThemeVariants(BadgeVariant.ERROR);
        finish(complete(null, error), message, raw, "XML ответа");
    }

    void clear() {
        removeAll();
        pending = null;
        requestParameters = null;
        sendingBadge = null;
        waitingNote = null;
        openResponse = null;
        entries.clear();
        historyCharacters = 0;
        trimmed = false;
        add(empty);
    }

    // ---------- entry lifecycle ----------

    private Card entry(String title) {
        if (empty.getParent().isPresent()) remove(empty);
        Card card = new Card();
        card.addThemeVariants(CardVariant.OUTLINED);
        card.setWidthFull();

        Span caption = new Span(title == null || title.isBlank() ? "Обмен" : title);
        caption.getElement().setAttribute("data-title", "");
        Span time = new Span(now());
        HorizontalLayout head = new HorizontalLayout();
        head.setAlignItems(FlexComponent.Alignment.CENTER);
        head.setWidthFull();
        head.add(caption, time);
        head.expand(caption);

        VerticalLayout body = new VerticalLayout();
        body.setPadding(false);
        body.setSpacing(true);
        card.add(head, body);

        add(card);
        entries.addLast(new Stored(card, 0));
        card.getElement().executeJs("this.scrollIntoView({block: 'nearest'});");
        return card;
    }

    private void dropPending() {
        if (pending == null) return;
        Stored stored = stored(pending);
        if (stored != null) {
            historyCharacters -= stored.characters();
            entries.remove(stored);
        }
        if (pending.getParent().orElse(null) == this) remove(pending);
        pending = null;
        requestParameters = null;
        sendingBadge = null;
        waitingNote = null;
    }

    /** An exchange is over: transient sending badge and waiting note must not linger. */
    private void removeWaiting(Card card) {
        if (sendingBadge != null && sendingBadge.getParent().orElse(null) == head(card)) {
            head(card).remove(sendingBadge);
        }
        if (waitingNote != null && waitingNote.getParent().orElse(null) == body(card)) {
            body(card).remove(waitingNote);
        }
        sendingBadge = null;
        waitingNote = null;
    }

    /** Keep the latest exchanges in full while older, possibly very large XML is released. */
    private void trimHistory() {
        while (entries.size() > 3
                && (entries.size() > MAX_MESSAGES || historyCharacters > MAX_HISTORY_CHARACTERS)) {
            Stored oldest = entries.removeFirst();
            historyCharacters -= oldest.characters();
            if (oldest.card().getParent().orElse(null) == this) remove(oldest.card());
            if (oldest.card() == pending) pending = null;
            if (!trimmed) {
                Span notice = new Span("Старые обмены скрыты для экономии памяти");
                addComponentAtIndex(1, notice);
                setAlignSelf(Alignment.CENTER, notice);
                trimmed = true;
            }
        }
    }

    private Stored stored(Card card) {
        for (Stored stored : entries) if (stored.card() == card) return stored;
        return null;
    }

    // ---------- content blocks ----------

    private static HorizontalLayout head(Card card) {
        return (HorizontalLayout) card.getChildren().findFirst().orElseThrow();
    }

    private static VerticalLayout body(Card card) {
        return (VerticalLayout) card.getChildren().skip(1).findFirst().orElseThrow();
    }

    /** The caption is marked with a data attribute; badges and the time span are ignored. */
    private static void setEntryTitle(Card card, String title) {
        head(card)
                .getChildren()
                .filter(Span.class::isInstance)
                .map(Span.class::cast)
                .filter(span -> span.getElement().hasAttribute("data-title"))
                .findFirst()
                .orElseThrow()
                .setText(title);
    }

    /** Collapsed request block; its parameters are shown together with the response. */
    private void addRequest(Card card, String xml, String label) {
        if (xml == null || xml.isBlank()) return;
        requestParameters = ExchangeParameters.from(xml);
        body(card).add(details("Запрос", label, xml));
        account(card, xml.length());
    }

    /** Takes the open entry, or a new one when nothing was requested, and sets its result badge. */
    private Card complete(String title, Badge result) {
        Card card = pending;
        pending = null;
        if (card == null) {
            requestParameters = null;
            card = entry(title);
        } else if (title != null && !title.isBlank()) {
            setEntryTitle(card, title);
        }
        removeWaiting(card);
        head(card).addComponentAsFirst(result);
        return card;
    }

    /**
     * Summary first, so the outcome is visible without opening XML; then the response, which closes
     * the previously opened one, and one row of request and response parameters.
     */
    private void finish(Card card, String summary, String raw, String rawLabel) {
        VerticalLayout body = body(card);
        if (summary != null && !summary.isBlank()) body.addComponentAsFirst(text(summary));
        Map<String, String> found =
                requestParameters == null ? new LinkedHashMap<>() : requestParameters;
        if (raw != null && !raw.isBlank()) {
            if (openResponse != null) openResponse.setOpened(false);
            openResponse = details(rawLabel, rawLabel, raw);
            body.add(openResponse);
            ExchangeParameters.from(raw)
                    .forEach(
                            (name, value) -> {
                                if (!found.containsValue(value)) found.putIfAbsent(name, value);
                            });
        }
        Component chips = chips(found);
        if (chips != null) body.add(chips);
        requestParameters = null;
        account(card, (summary == null ? 0 : summary.length()) + (raw == null ? 0 : raw.length()));
    }

    private void account(Card card, int added) {
        Stored stored = stored(card);
        if (stored == null) return;
        entries.remove(stored);
        entries.addLast(new Stored(card, stored.characters() + added));
        historyCharacters += added;
        trimHistory();
    }

    /** Clickable parameter chips; each copies the value and offers it to the form. */
    private Component chips(Map<String, String> found) {
        if (found.isEmpty() || onReuse == null) return null;
        FlexLayout chips = new FlexLayout();
        chips.setWidthFull();
        chips.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        chips.setAlignItems(FlexComponent.Alignment.CENTER);
        chips.add(new Span("Параметры:"));
        found.forEach(
                (name, value) -> {
                    Button chip =
                            new Button(name + ": " + shorten(value), VaadinIcon.COPY.create());
                    chip.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
                    chip.getElement()
                            .setAttribute("title", "Скопировать и подставить в форму: " + value);
                    chip.getElement().setAttribute("aria-label", name + ": " + value);
                    chip.addClickListener(
                            event -> {
                                copy(value);
                                onReuse.accept(new Parameter(name, value));
                                event.getSource().setIcon(VaadinIcon.CHECK.create());
                            });
                    chips.add(chip);
                });
        return chips;
    }

    /** Writes to the clipboard on the client and confirms with a short notification. */
    private void copy(String value) {
        UI.getCurrent().getPage().executeJs("navigator.clipboard.writeText($0)", value);
        Notification.show("Скопировано: " + shorten(value), 2000, Position.BOTTOM_END);
    }

    private static String shorten(String value) {
        return value.length() > 40 ? value.substring(0, 39) + "…" : value;
    }

    /** EPP 1xxx codes and HTTP 2xx are successful; 2xxx EPP codes and 4xx-5xx are failures. */
    private static Badge state(String value) {
        boolean success =
                value.matches("1\\d{3}")
                        || "greeting".equals(value)
                        || "doc".equals(value)
                        || http(value, 200, 299);
        boolean failure = value.matches("2\\d{3}") || http(value, 400, 599);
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

    private static boolean http(String value, int first, int last) {
        if (!value.startsWith("HTTP ")) return false;
        try {
            int status = Integer.parseInt(value.substring(5).trim());
            return status >= first && status <= last;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    /** XML is formatted in a read-only editor only when opened; other content stays plain text. */
    private static Details details(String summary, String label, String content) {
        Details details = new Details(summary);
        details.setWidthFull();
        // Closed history entries need neither a parsed document nor a running code editor.
        details.addOpenedChangeListener(
                event -> {
                    if (!event.isOpened() || details.getContent().findAny().isPresent()) return;
                    if (content.stripLeading().startsWith("<")) {
                        XmlCodeEditor raw = new XmlCodeEditor(label);
                        raw.setHeight("20rem");
                        raw.setReadOnly(true);
                        raw.setValue(XmlFormatting.forDisplay(content));
                        details.add(raw);
                    } else {
                        TextArea raw = text(content);
                        raw.setLabel(label);
                        details.add(raw);
                    }
                });
        return details;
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

    private static String now() {
        return LocalTime.now().format(TIME);
    }
}
