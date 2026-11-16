package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.tabs.TabsVariant;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded, searchable exchanges, newest first. XML editors are created only when expanded. */
final class ExchangeLog extends VerticalLayout {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_MESSAGES = 80;
    private static final long MAX_HISTORY_CHARACTERS = 4L * 1024 * 1024;

    /** A short label, a colon, then the value: «Домен: example.kz», «NS:». */
    private static final Pattern SUMMARY_PAIR =
            Pattern.compile("([^:\\s][^:]{0,38}):(?:\\s+(.*))?");

    private static final class Entry {
        final Div card = new Div();
        final Span dot = new Span();
        final Span number = new Span();
        final Span heading = new Span();
        final Span command = new Span();
        final Span object = new Span();
        final HorizontalLayout state = new HorizontalLayout();
        final VerticalLayout body = new VerticalLayout();
        final Details details = new Details("XML");
        final Button window = new Button(VaadinIcon.EXPAND_SQUARE.create());
        final Map<String, String> parameters = new LinkedHashMap<>();
        String title = "Обмен";
        String summary = "";
        String request = "";
        String requestLabel = "";
        String response = "";
        String responseLabel = "";
        String search = "";
        boolean failure;
        int characters;
    }

    record Parameter(String label, String value) {}

    private final Component empty = emptyState();
    private final Span count = new Span("0 записей");
    private final TextField search = new TextField("Поиск");
    private final Tabs filters = new Tabs();
    private final Deque<Entry> entries = new ArrayDeque<>();
    private final Consumer<Parameter> onReuse;
    private Entry pending;
    private Badge sendingBadge;
    private Component waitingNote;
    private Details openDetails;
    private long historyCharacters;
    private Component trimmedNotice;
    private int sequence;

    /** «1 запись», «3 записи», «11 записей»: the counter reads as Russian, not as a code. */
    static String records(int value) {
        int lastTwo = Math.abs(value) % 100;
        int last = lastTwo % 10;
        String noun =
                lastTwo >= 11 && lastTwo <= 14
                        ? "записей"
                        : last == 1 ? "запись" : last >= 2 && last <= 4 ? "записи" : "записей";
        return value + " " + noun;
    }

    ExchangeLog(Consumer<Parameter> onReuse) {
        this.onReuse = onReuse;
        setWidthFull();
        setPadding(false);
        addClassName("exchange-log");
        getElement().setAttribute("role", "log");
        getElement().setAttribute("aria-label", "Журнал обмена с сервером, новые записи сверху");
        count.addClassName("journal-count");
        search.setPlaceholder("Объект, операция или результат");
        search.setClearButtonVisible(true);
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        Ui.requirement(search, false);
        search.setValueChangeMode(ValueChangeMode.EAGER);
        search.addValueChangeListener(event -> filter());
        filters.add(
                new Tab("Все"),
                new Tab("Домены"),
                new Tab("Контакты"),
                new Tab("Хосты"),
                new Tab("Ошибки"));
        filters.addThemeVariants(TabsVariant.SMALL);
        filters.setWidthFull();
        filters.addSelectedChangeListener(event -> filter());
        add(empty);
    }

    Span count() {
        return count;
    }

    Component filters() {
        VerticalLayout controls = new VerticalLayout(search, filters);
        controls.setPadding(false);
        controls.setSpacing(false);
        controls.addClassName("journal-filters");
        controls.setWidthFull();
        // Column titles over the rows; .exchange-columns shares the row grid in styles.css.
        Div columns =
                new Div(
                        new Span(),
                        new Span("№"),
                        new Span("Время"),
                        new Span("Команда · объект"),
                        new Span("Результат"));
        columns.addClassName("exchange-columns");
        columns.getElement().setAttribute("aria-hidden", "true");
        VerticalLayout box = new VerticalLayout(controls, columns);
        box.setPadding(false);
        box.setSpacing(false);
        box.setWidthFull();
        return box;
    }

    void request(String title, String xml, String detailsLabel) {
        dropPending();
        Entry entry = entry(title);
        pending = entry;
        sendingBadge = new Badge("TX…");
        entry.state.addComponentAsFirst(sendingBadge);
        addRequest(entry, xml, detailsLabel);
        filter();
    }

    void waiting(String text) {
        if (pending == null) request("Обмен", "", "");
        if (waitingNote != null) pending.body.remove(waitingNote);
        ProgressBar progress = new ProgressBar();
        progress.setIndeterminate(true);
        progress.setWidth("4rem");
        HorizontalLayout note = new HorizontalLayout(progress, Ui.secondary(new Span(text)));
        note.setAlignItems(FlexComponent.Alignment.CENTER);
        waitingNote = note;
        pending.body.add(note);
    }

    VerticalLayout reply(String title, String code, String summary, String raw, String rawLabel) {
        return reply(title, code, summary, "", "", raw, rawLabel);
    }

    VerticalLayout reply(
            String title,
            String code,
            String summary,
            String request,
            String requestLabel,
            String raw,
            String rawLabel) {
        Entry entry = complete(title, state(code), failureCode(code));
        if (entry.request.isEmpty()) addRequest(entry, request, requestLabel);
        finish(entry, summary, raw, rawLabel);
        return entry.body;
    }

    void failure(String message, String raw) {
        Badge error = new Badge("ERR");
        error.addClassName("exchange-result");
        error.addThemeVariants(BadgeVariant.ERROR);
        finish(complete(null, error, true), message, raw, "Ответ");
    }

    void clear() {
        removeAll();
        pending = null;
        sendingBadge = null;
        waitingNote = null;
        openDetails = null;
        entries.clear();
        historyCharacters = 0;
        trimmedNotice = null;
        sequence = 0;
        search.clear();
        filters.setSelectedIndex(0);
        add(empty);
        filter();
    }

    private Entry entry(String title) {
        Entry entry = new Entry();
        if (title != null && !title.isBlank()) entry.title = title;
        entry.card.addClassName("exchange-entry");
        // Table row: status dot · number · time · command and object · result.
        entry.dot.addClassName("exchange-dot");
        entry.dot.getElement().setAttribute("aria-hidden", "true");
        entry.number.addClassName("exchange-number");
        entry.number.setText(String.valueOf(++sequence));
        entry.heading.addClassName("exchange-title");
        entry.command.addClassName("exchange-command");
        entry.object.addClassName("exchange-object");
        entry.heading.add(entry.command, entry.object);
        showTitle(entry);
        Span time = new Span(LocalTime.now().format(TIME));
        time.addClassName("exchange-time");
        entry.window.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.SMALL);
        entry.window.setTooltipText("Открыть сведения об обмене в отдельном окне");
        entry.window.setAriaLabel("Открыть сведения об обмене в отдельном окне");
        entry.window.setVisible(false);
        entry.window.addClickListener(
                event ->
                        new ExchangeWindow(
                                        entry.title,
                                        entry.summary,
                                        entry.request,
                                        entry.requestLabel,
                                        entry.response,
                                        entry.responseLabel)
                                .open());
        entry.state.setPadding(false);
        entry.state.setSpacing(false);
        entry.state.setAlignItems(FlexComponent.Alignment.CENTER);
        entry.state.add(entry.window);
        Div header = new Div(entry.dot, entry.number, time, entry.heading, entry.state);
        header.addClassName("exchange-header");
        entry.body.setPadding(false);
        entry.body.addClassName("exchange-body");
        entry.details.setWidthFull();
        entry.details.addClassName("exchange-xml");
        entry.details.setVisible(false);
        entry.details.addOpenedChangeListener(
                event -> {
                    if (!event.isOpened()) return;
                    if (openDetails != null && openDetails != entry.details)
                        openDetails.setOpened(false);
                    openDetails = entry.details;
                    if (entry.details.getContent().findAny().isEmpty()) buildDetails(entry);
                });
        entry.card.add(header, entry.body, entry.details);
        addComponentAsFirst(entry.card);
        entries.addLast(entry);
        entry.card.getElement().executeJs("this.closest('vaadin-scroller')?.scrollTo({top: 0});");
        filter();
        return entry;
    }

    /** «domain:check · example.kz» becomes a bold command and a plain object, like a table row. */
    private static void showTitle(Entry entry) {
        int split = entry.title.indexOf(" · ");
        entry.command.setText(split < 0 ? entry.title : entry.title.substring(0, split));
        entry.object.setText(split < 0 ? "" : entry.title.substring(split + 3));
        entry.heading.getElement().setAttribute("title", entry.title);
    }

    private void dropPending() {
        if (pending == null) return;
        if (entries.remove(pending)) historyCharacters -= pending.characters;
        remove(pending.card);
        pending = null;
        sendingBadge = null;
        waitingNote = null;
    }

    private Entry complete(String title, Badge result, boolean failure) {
        Entry entry = pending;
        pending = null;
        if (entry == null) entry = entry(title);
        else if (title != null && !title.isBlank()) {
            entry.title = title;
            showTitle(entry);
        }
        if (sendingBadge != null) entry.state.remove(sendingBadge);
        if (waitingNote != null) entry.body.remove(waitingNote);
        sendingBadge = null;
        waitingNote = null;
        entry.failure = failure;
        entry.card.getElement().setAttribute("data-outcome", failure ? "error" : "success");
        entry.state.addComponentAsFirst(result);
        return entry;
    }

    private void addRequest(Entry entry, String raw, String label) {
        if (raw == null || raw.isBlank()) return;
        entry.request = raw;
        entry.requestLabel = label;
        entry.parameters.putAll(ExchangeParameters.from(raw));
        entry.details.setVisible(true);
        entry.window.setVisible(true);
        account(entry, raw.length());
    }

    private void finish(Entry entry, String summary, String raw, String rawLabel) {
        if (summary != null && !summary.isBlank()) {
            entry.summary = summary;
            Scroller box = Ui.scroller(summaryTable(summary));
            box.setWidthFull();
            box.setMaxHeight("9rem");
            entry.body.addComponentAsFirst(box);
        }
        if (raw != null && !raw.isBlank()) {
            entry.response = raw;
            entry.responseLabel = rawLabel;
            ExchangeParameters.from(raw)
                    .forEach(
                            (name, value) -> {
                                if (!entry.parameters.containsValue(value))
                                    entry.parameters.putIfAbsent(name, value);
                            });
            entry.details.setVisible(true);
            entry.window.setVisible(true);
        }
        entry.details.removeAll();
        if (entry.details.isOpened()) buildDetails(entry);
        entry.search =
                (entry.title
                                + " "
                                + entry.summary
                                + " "
                                + String.join(" ", entry.parameters.values()))
                        .toLowerCase(Locale.ROOT);
        account(entry, (summary == null ? 0 : summary.length()) + (raw == null ? 0 : raw.length()));
        filter();
    }

    /**
     * «Ключ: значение» lines become a two-column key/value table, other lines (the server message,
     * warnings) span both columns, so a reply no longer reads as one grey block.
     */
    private static Component summaryTable(String summary) {
        Div table = new Div();
        table.addClassName("exchange-summary");
        for (String line : summary.strip().split("\\R")) {
            if (line.isBlank()) continue;
            Matcher pair = SUMMARY_PAIR.matcher(line.strip());
            if (pair.matches()) {
                Span key = new Span(pair.group(1));
                key.addClassName("exchange-summary-key");
                Span value = new Span(pair.group(2) == null ? "—" : pair.group(2));
                value.addClassName("exchange-summary-value");
                table.add(key, value);
            } else {
                Span text = new Span(line.strip());
                text.addClassName("exchange-summary-line");
                table.add(text);
            }
        }
        return table;
    }

    private void buildDetails(Entry entry) {
        VerticalLayout content = new VerticalLayout();
        content.setPadding(false);
        content.setWidthFull();
        Tabs tabs = new Tabs();
        tabs.addThemeVariants(TabsVariant.SMALL);
        Map<Tab, String[]> sources = new LinkedHashMap<>();
        if (!entry.response.isBlank())
            sources.put(new Tab("Ответ"), new String[] {entry.responseLabel, entry.response});
        if (!entry.request.isBlank())
            sources.put(new Tab("Запрос"), new String[] {entry.requestLabel, entry.request});
        sources.keySet().forEach(tabs::add);
        Div raw = new Div();
        raw.setWidthFull();
        Consumer<Tab> show =
                tab -> {
                    raw.removeAll();
                    String[] source = sources.get(tab);
                    if (source == null) return;
                    Button copy =
                            new Button(
                                    "Скопировать",
                                    VaadinIcon.COPY.create(),
                                    event -> {
                                        UI.getCurrent()
                                                .getPage()
                                                .executeJs(
                                                        "navigator.clipboard.writeText($0)",
                                                        source[1]);
                                        Notification.show(
                                                "Текст скопирован",
                                                1800,
                                                Notification.Position.BOTTOM_END);
                                    });
                    copy.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.SMALL);
                    raw.add(copy, raw(source[0], source[1]));
                };
        tabs.addSelectedChangeListener(event -> show.accept(event.getSelectedTab()));
        content.add(tabs, raw);
        show.accept(tabs.getSelectedTab());
        Component chips = chips(entry.parameters);
        if (chips != null) content.add(chips);
        entry.details.add(content);
    }

    private static Component raw(String label, String content) {
        if (content.stripLeading().startsWith("<")) {
            XmlCodeEditor editor = new XmlCodeEditor("");
            editor.setAccessibleName(label);
            editor.setWidthFull();
            editor.setHeight("20rem");
            editor.setReadOnly(true);
            editor.setValue(XmlFormatting.forDisplay(content));
            return editor;
        }
        TextArea text = new TextArea(label);
        text.setWidthFull();
        text.setHeight("16rem");
        text.setReadOnly(true);
        text.setValue(content);
        return text;
    }

    private Component chips(Map<String, String> found) {
        if (found.isEmpty() || onReuse == null) return null;
        FlexLayout chips = new FlexLayout();
        chips.addClassName("exchange-parameters");
        chips.setWidthFull();
        chips.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        chips.add(Ui.secondary(new Span("Подставить в форму:")));
        found.forEach(
                (name, value) -> {
                    Button chip =
                            new Button(name + ": " + Ui.shorten(value), VaadinIcon.COPY.create());
                    chip.addThemeVariants(ButtonVariant.TERTIARY, ButtonVariant.SMALL);
                    chip.getElement()
                            .setAttribute("title", "Скопировать и подставить в форму: " + value);
                    chip.addClickListener(
                            event -> {
                                Ui.copy(value);
                                onReuse.accept(new Parameter(name, value));
                            });
                    chips.add(chip);
                });
        return chips;
    }

    private void account(Entry entry, int added) {
        if (!entries.contains(entry)) return;
        entry.characters += added;
        historyCharacters += added;
        while (entries.size() > 3
                && (entries.size() > MAX_MESSAGES || historyCharacters > MAX_HISTORY_CHARACTERS)) {
            Entry oldest = entries.removeFirst();
            historyCharacters -= oldest.characters;
            remove(oldest.card);
            if (openDetails == oldest.details) openDetails = null;
            if (trimmedNotice == null) {
                trimmedNotice =
                        Ui.secondary(
                                new Span(
                                        "Ранние записи исключены из журнала для ограничения использования памяти"));
                add(trimmedNotice);
            }
        }
    }

    private void filter() {
        String query = search.getValue().trim().toLowerCase(Locale.ROOT);
        int category = filters.getSelectedIndex();
        long visible = 0;
        for (Entry entry : entries) {
            String haystack =
                    entry.search.isEmpty()
                            ? (entry.title + " " + String.join(" ", entry.parameters.values()))
                                    .toLowerCase(Locale.ROOT)
                            : entry.search;
            boolean match =
                    haystack.contains(query)
                            && switch (category) {
                                case 1 -> entry.title.startsWith("domain:");
                                case 2 -> entry.title.startsWith("contact:");
                                case 3 -> entry.title.startsWith("host:");
                                case 4 -> entry.failure;
                                default -> true;
                            };
            entry.card.setVisible(match);
            if (match) visible++;
        }
        count.setText(
                visible == entries.size()
                        ? records(entries.size())
                        : visible + " из " + records(entries.size()));
        empty.setVisible(entries.isEmpty());
    }

    private static Badge state(String value) {
        boolean success =
                value.matches("1\\d{3}")
                        || "greeting".equals(value)
                        || "doc".equals(value)
                        || http(value, 200, 299);
        // Result stamps read like HTTP's «200 OK»: «1000 OK», «2303 ERR», a bare code otherwise.
        Badge badge =
                new Badge(success ? value + " OK" : failureCode(value) ? value + " ERR" : value);
        badge.addClassName("exchange-result");
        if (success) badge.addThemeVariants(BadgeVariant.SUCCESS);
        else if (failureCode(value)) badge.addThemeVariants(BadgeVariant.ERROR);
        return badge;
    }

    private static boolean failureCode(String value) {
        return value.matches("2\\d{3}") || http(value, 400, 599);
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

    private static Component emptyState() {
        VerticalLayout box =
                new VerticalLayout(
                        new Span("ЖУРНАЛ ОБМЕНА ПУСТ"),
                        new Span(
                                "Запросы и ответы отображаются в обратном хронологическом порядке"));
        box.addClassName("epp-empty");
        box.setSpacing(false);
        box.setAlignItems(Alignment.CENTER);
        return box;
    }
}
