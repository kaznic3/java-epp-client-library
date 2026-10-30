package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.details.DetailsVariant;
import com.vaadin.flow.component.html.H5;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.textfield.TextArea;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Bounded history of exchanges. One card per exchange instead of request and reply bubbles: the
 * title with time and state badge, the summary, collapsed request and response XML, copyable
 * parameters, and a window with the whole exchange. Content lives in page memory and is cleared on
 * logout.
 */
final class ExchangeLog extends VerticalLayout {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_MESSAGES = 80;
    private static final long MAX_HISTORY_CHARACTERS = 4L * 1024 * 1024;

    /** One card and what its window shows; the texts are already held by the card's blocks. */
    private static final class Entry {
        final Card card = new Card();
        final HorizontalLayout state = new HorizontalLayout();
        final VerticalLayout body = new VerticalLayout();
        final Button window = new Button(VaadinIcon.EXPAND_SQUARE.create());
        String title = "Обмен";
        String summary = "";
        String request = "";
        String requestLabel = "";
        String response = "";
        String responseLabel = "";
        int characters;
    }

    /** A labeled value from an exchange that the user can put back into the form. */
    record Parameter(String label, String value) {}

    private final Component empty = emptyState();
    private final Deque<Entry> entries = new ArrayDeque<>();
    private final Consumer<Parameter> onReuse;
    private Entry pending;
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
        add(empty);
    }

    /** Opens one journal entry with the request XML; {@link #reply} completes it. */
    void request(String title, String xml, String detailsLabel) {
        dropPending();
        requestParameters = null;
        Entry entry = entry(title);
        pending = entry;
        sendingBadge = new Badge("Отправляется…");
        entry.state.addComponentAsFirst(sendingBadge);
        addRequest(entry, xml, detailsLabel);
    }

    /** Status note on the open entry, for example a multi-step document or RDAP wait. */
    void waiting(String text) {
        if (pending == null) {
            request("Обмен", "", "");
        }
        ProgressBar progress = new ProgressBar();
        progress.setIndeterminate(true);
        progress.setWidth("4rem");
        HorizontalLayout note = new HorizontalLayout(progress, Ui.secondary(new Span(text)));
        note.setAlignItems(FlexComponent.Alignment.CENTER);
        note.getElement().setAttribute("data-waiting", "");
        waitingNote = note;
        pending.body.add(note);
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
        Entry entry = complete(title, state(code));
        if (requestParameters == null) addRequest(entry, request, requestLabel);
        finish(entry, summary, raw, rawLabel);
        return entry.body;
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

    private Entry entry(String title) {
        if (empty.getParent().isPresent()) remove(empty);
        Entry entry = new Entry();
        if (title != null && !title.isBlank()) entry.title = title;
        entry.card.setWidthFull();
        entry.card.setTitle(entry.title);
        entry.card.setSubtitle(now());
        entry.window.addThemeVariants(ButtonVariant.TERTIARY);
        entry.window.setTooltipText("Открыть обмен в окне");
        entry.window.setAriaLabel("Открыть обмен в окне");
        entry.window.setVisible(false);
        entry.window.addClickListener(event -> openWindow(entry));
        entry.state.setAlignItems(FlexComponent.Alignment.CENTER);
        entry.state.add(entry.window);
        entry.card.setHeaderSuffix(entry.state);
        entry.body.setPadding(false);
        entry.body.setSpacing(true);
        entry.card.add(entry.body);

        add(entry.card);
        entries.addLast(entry);
        entry.card.getElement().executeJs("this.scrollIntoView({block: 'nearest'});");
        return entry;
    }

    private static void openWindow(Entry entry) {
        new ExchangeWindow(
                        entry.title,
                        entry.summary,
                        entry.request,
                        entry.requestLabel,
                        entry.response,
                        entry.responseLabel)
                .open();
    }

    private void dropPending() {
        if (pending == null) return;
        if (entries.remove(pending)) historyCharacters -= pending.characters;
        if (pending.card.getParent().orElse(null) == this) remove(pending.card);
        pending = null;
        requestParameters = null;
        sendingBadge = null;
        waitingNote = null;
    }

    /** An exchange is over: transient sending badge and waiting note must not linger. */
    private void removeWaiting(Entry entry) {
        if (sendingBadge != null && sendingBadge.getParent().orElse(null) == entry.state) {
            entry.state.remove(sendingBadge);
        }
        if (waitingNote != null && waitingNote.getParent().orElse(null) == entry.body) {
            entry.body.remove(waitingNote);
        }
        sendingBadge = null;
        waitingNote = null;
    }

    /** Keep the latest exchanges in full while older, possibly very large XML is released. */
    private void trimHistory() {
        while (entries.size() > 3
                && (entries.size() > MAX_MESSAGES || historyCharacters > MAX_HISTORY_CHARACTERS)) {
            Entry oldest = entries.removeFirst();
            historyCharacters -= oldest.characters;
            if (oldest.card.getParent().orElse(null) == this) remove(oldest.card);
            if (oldest == pending) pending = null;
            if (!trimmed) {
                Badge notice = new Badge("Старые обмены скрыты для экономии памяти");
                addComponentAsFirst(notice);
                setAlignSelf(Alignment.CENTER, notice);
                trimmed = true;
            }
        }
    }

    // ---------- content blocks ----------

    /** Collapsed request block; its parameters are shown together with the response. */
    private void addRequest(Entry entry, String xml, String label) {
        if (xml == null || xml.isBlank()) return;
        requestParameters = ExchangeParameters.from(xml);
        entry.request = xml;
        entry.requestLabel = label;
        entry.window.setVisible(true);
        entry.body.add(details("Запрос", label, xml));
        account(entry, xml.length());
    }

    /** Takes the open entry, or a new one when nothing was requested, and sets its result badge. */
    private Entry complete(String title, Badge result) {
        Entry entry = pending;
        pending = null;
        if (entry == null) {
            requestParameters = null;
            entry = entry(title);
        } else if (title != null && !title.isBlank()) {
            entry.title = title;
            entry.card.setTitle(title);
        }
        removeWaiting(entry);
        entry.state.addComponentAsFirst(result);
        return entry;
    }

    /**
     * Summary first, so the outcome is visible without opening XML; then the response, which closes
     * the previously opened one, and one row of request and response parameters.
     */
    private void finish(Entry entry, String summary, String raw, String rawLabel) {
        VerticalLayout body = entry.body;
        if (summary != null && !summary.isBlank()) {
            entry.summary = summary;
            body.addComponentAsFirst(text(summary));
        }
        Map<String, String> found =
                requestParameters == null ? new LinkedHashMap<>() : requestParameters;
        if (raw != null && !raw.isBlank()) {
            if (openResponse != null) openResponse.setOpened(false);
            openResponse = details(rawLabel, rawLabel, raw);
            body.add(openResponse);
            entry.response = raw;
            entry.responseLabel = rawLabel;
            entry.window.setVisible(true);
            ExchangeParameters.from(raw)
                    .forEach(
                            (name, value) -> {
                                if (!found.containsValue(value)) found.putIfAbsent(name, value);
                            });
        }
        Component chips = chips(found);
        if (chips != null) body.add(chips);
        requestParameters = null;
        account(entry, (summary == null ? 0 : summary.length()) + (raw == null ? 0 : raw.length()));
    }

    private void account(Entry entry, int added) {
        if (!entries.contains(entry)) return;
        entry.characters += added;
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
        chips.add(Ui.secondary(new Span("Параметры:")));
        found.forEach(
                (name, value) -> {
                    Button chip =
                            new Button(name + ": " + Ui.shorten(value), VaadinIcon.COPY.create());
                    chip.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.SMALL);
                    chip.getElement()
                            .setAttribute("title", "Скопировать и подставить в форму: " + value);
                    chip.getElement().setAttribute("aria-label", name + ": " + value);
                    chip.addClickListener(
                            event -> {
                                Ui.copy(value);
                                onReuse.accept(new Parameter(name, value));
                                event.getSource().setIcon(VaadinIcon.CHECK.create());
                            });
                    chips.add(chip);
                });
        return chips;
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
        details.addThemeVariants(DetailsVariant.FILLED);
        // Closed history entries need neither a parsed document nor a running code editor.
        details.addOpenedChangeListener(
                event -> {
                    if (!event.isOpened() || details.getContent().findAny().isPresent()) return;
                    if (content.stripLeading().startsWith("<")) {
                        XmlCodeEditor raw = new XmlCodeEditor("");
                        raw.setAccessibleName(label);
                        raw.setHeight("20rem");
                        raw.setReadOnly(true);
                        raw.setValue(XmlFormatting.forDisplay(content));
                        details.add(raw);
                    } else {
                        TextArea raw = new TextArea(label);
                        raw.setWidthFull();
                        raw.setMinHeight("5rem");
                        raw.setMaxHeight("18rem");
                        raw.setReadOnly(true);
                        raw.setValue(content);
                        details.add(raw);
                    }
                });
        return details;
    }

    /** The outcome as plain text; a long one scrolls inside the card. */
    private static Component text(String value) {
        Paragraph text = new Paragraph(value);
        text.getStyle().set("white-space", "pre-line").set("margin", "0");
        Scroller box = Ui.scroller(text);
        box.setWidthFull();
        box.setMaxHeight("16rem");
        return box;
    }

    private static Component emptyState() {
        Icon icon = VaadinIcon.EXCHANGE.create();
        icon.setSize("2rem");
        icon.setColor("var(--vaadin-text-color-secondary)");
        VerticalLayout box =
                new VerticalLayout(
                        icon,
                        new H5("Обменов пока нет"),
                        Ui.secondary(
                                new Span(
                                        "Здесь появятся отправленные запросы и ответы сервера. "
                                                + "XML хранится только на этой странице и"
                                                + " очищается при выходе.")));
        box.setAlignItems(Alignment.CENTER);
        box.getStyle().set("text-align", "center");
        return box;
    }

    private static String now() {
        return LocalTime.now().format(TIME);
    }
}
